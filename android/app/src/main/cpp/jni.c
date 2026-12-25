#include <jni.h>
#include <android/log.h>
#include <arpa/inet.h>
#include <netinet/in.h>
#include <pthread.h>
#include <stdarg.h>
#include <stdio.h>
#include <stdlib.h>
#include <string.h>
#include <sys/socket.h>
#include <sys/time.h>
#include <time.h>
#include <unistd.h>

#include "usb_backend.h"
#include "usb_dvbs2_engine.h"
#include "avl62x1.h"
#include "it9300.h"
#include "ts_services.h"

#define UDP_PORT 5560

static pthread_mutex_t lock = PTHREAD_MUTEX_INITIALIZER;
static char text[8192];

static void add_line(const char *line)
{
    __android_log_print(ANDROID_LOG_INFO, "UyduTV", "%s", line);
    pthread_mutex_lock(&lock);
    if (strlen(text) + strlen(line) < sizeof(text) - 1)
        strcat(text, line);
    pthread_mutex_unlock(&lock);
}

static void on_stage(int percent, const char *stage)
{
    char line[256];
    snprintf(line, sizeof(line), "%%%d %s\n", percent, stage);
    add_line(line);
}

/* Dikey (13 V) icin denenecek yontemler.
 * 0-2: demodulatorun iki kontrol yazmaci. 3 ve sonrasi: koprunun bos
 * bacaklari. GPIO1, GPIO2 (reset) ve GPIO5 (tuner beslemesi) kullanilmaz. */
static const int free_pins[] = {2, 3, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15};
#define PIN_COUNT ((int)(sizeof(free_pins) / sizeof(free_pins[0])))
#define VERTICAL_COUNT (3 + 2 * PIN_COUNT)

static volatile int vertical_method;
static int driven_pin = -1;

/* Surucunun gerilim fonksiyonunun yerine gecer (CMakeLists: --wrap) */
int __wrap_avl62x1_set_lnb_voltage(it9300 *bridge, uint8_t addr,
        unsigned volts)
{
    /* onceki denemede surulen bacagi serbest birak (giris yap) */
    if (driven_pin >= 0) {
        uint8_t level;
        it9300_gpio_read(bridge, driven_pin, &level);
        driven_pin = -1;
    }

    uint32_t enable = volts ? 1 : 0;
    uint32_t select = volts == 18 ? 1 : 0;
    int method = vertical_method;
    if (volts == 13) {
        if (method == 1) {
            enable = 0;
        } else if (method == 2) {
            enable = 0;
            select = 1;
        } else if (method >= 3 && method < VERTICAL_COUNT) {
            driven_pin = free_pins[(method - 3) / 2];
            it9300_gpio_set(bridge, driven_pin, (method - 3) % 2 == 0);
        }
    }

    int rc = avl62x1_write32(bridge, addr, 0x12000cu, enable);
    if (rc != 0)
        return rc;
    return avl62x1_write32(bridge, addr, 0x120008u, select);
}

JNIEXPORT jint JNICALL
Java_com_yasar_uydutv_MainActivity_verticalCount(JNIEnv *env, jclass cls)
{
    return VERTICAL_COUNT;
}

JNIEXPORT void JNICALL
Java_com_yasar_uydutv_MainActivity_setVertical(JNIEnv *env, jclass cls,
        jint method)
{
    vertical_method = method;
}

JNIEXPORT jstring JNICALL
Java_com_yasar_uydutv_MainActivity_openTuner(JNIEnv *env, jclass cls,
        jint fd, jint vid, jint pid, jstring directory)
{
    const char *dir = (*env)->GetStringUTFChars(env, directory, NULL);
    if (chdir(dir) != 0)
        add_line("Klasor acilamadi.\n");
    (*env)->ReleaseStringUTFChars(env, directory, dir);

    dtv_usb_set_system_device(fd, (uint16_t)vid, (uint16_t)pid);

    usb_dvbs2_engine_host host;
    memset(&host, 0, sizeof(host));
    host.log = add_line;
    host.error = add_line;
    host.stage = on_stage;

    usb_dvbs2_engine_config config;
    memset(&config, 0, sizeof(config));
    config.profile_key = "auto";
    config.udp_port = UDP_PORT;

    int result = usb_dvbs2_engine_open(&config, &host);
    add_line(result == 0 ? "\nTUNER HAZIR!\n" : "\nTuner hazirlanamadi.\n");

    pthread_mutex_lock(&lock);
    jstring out = (*env)->NewStringUTF(env, text);
    pthread_mutex_unlock(&lock);
    return out;
}

JNIEXPORT jboolean JNICALL
Java_com_yasar_uydutv_MainActivity_tune(JNIEnv *env, jclass cls,
        jint frequency, jint symbolRate, jboolean horizontal)
{
    pthread_mutex_lock(&lock);
    text[0] = '\0';
    pthread_mutex_unlock(&lock);

    return usb_dvbs2_engine_tune_rf((uint32_t)frequency,
            (uint32_t)symbolRate, horizontal ? 1 : 0, 0) == 0;
}

static long now_ms(void)
{
    struct timespec t;
    clock_gettime(CLOCK_MONOTONIC, &t);
    return t.tv_sec * 1000L + t.tv_nsec / 1000000L;
}

/* Yayinin tamamini birkac saniye dosyaya kaydeder */
static long capture(const char *path, long duration_ms)
{
    int sock = socket(AF_INET, SOCK_DGRAM, 0);
    if (sock < 0)
        return -1;
    int reuse = 1;
    int buffer_size = 4 * 1024 * 1024;
    struct timeval timeout = {0, 200000};
    setsockopt(sock, SOL_SOCKET, SO_REUSEADDR, &reuse, sizeof(reuse));
    setsockopt(sock, SOL_SOCKET, SO_RCVBUF, &buffer_size, sizeof(buffer_size));
    setsockopt(sock, SOL_SOCKET, SO_RCVTIMEO, &timeout, sizeof(timeout));

    struct sockaddr_in address;
    memset(&address, 0, sizeof(address));
    address.sin_family = AF_INET;
    address.sin_port = htons(UDP_PORT);
    address.sin_addr.s_addr = inet_addr("127.0.0.1");
    if (bind(sock, (struct sockaddr *)&address, sizeof(address)) != 0) {
        close(sock);
        return -1;
    }

    FILE *file = fopen(path, "wb");
    if (!file) {
        close(sock);
        return -1;
    }

    long total = 0;
    long end = now_ms() + duration_ms;
    unsigned char packet[2048];
    while (now_ms() < end) {
        ssize_t n = recv(sock, packet, sizeof(packet), 0);
        if (n > 0) {
            fwrite(packet, 1, (size_t)n, file);
            total += n;
        }
    }
    fclose(file);
    close(sock);
    return total;
}

/* Listeye bir satir ekler; sigmazsa eklemez */
static void append(char *list, size_t size, size_t *used,
        const char *format, ...)
{
    va_list args;
    va_start(args, format);
    int n = vsnprintf(list + *used, size - *used, format, args);
    va_end(args);
    if (n < 0 || (size_t)n >= size - *used) {
        list[*used] = '\0';
        return;
    }
    *used += (size_t)n;
}

/* Satirlar:
 *   T|frekans|sembol|H-V              uydunun yayinladigi frekans listesi
 *   C|servis|pmt|video|ses|isim       bu frekanstaki sifresiz TV kanali */
JNIEXPORT jbyteArray JNICALL
Java_com_yasar_uydutv_MainActivity_scan(JNIEnv *env, jclass cls,
        jint seconds)
{
    static char list[32768];
    size_t used = 0;
    list[0] = '\0';

    /* servis 0 = filtre yok, yayinin tamami gelir */
    usb_dvbs2_engine_set_channel(0, 0x1fff, 0x1fff, 0x1fff, 0x1fff, 0, 0);

    long size = capture("scan.ts", seconds * 1000L);
    dtv_ts_scan_result *result = calloc(1, sizeof(*result));
    if (size > 0 && result) {
        dtv_ts_scan_file("scan.ts", result);
        for (size_t i = 0; i < result->network_tp_count; i++) {
            const dtv_ts_network_tp *t = &result->network_tps[i];
            /* sadece 42.0 Dogu (Turksat) */
            if (t->orbital_tenths != 420 || !t->east)
                continue;
            append(list, sizeof(list), &used, "T|%u|%u|%c\n",
                    t->frequency_mhz, t->symbol_rate_ksps, t->polarization);
        }
        for (size_t i = 0; i < result->service_count; i++) {
            const dtv_ts_service *s = &result->services[i];
            if (!s->on_this_transport || !s->has_video || s->scrambled)
                continue;
            append(list, sizeof(list), &used, "C|%u|%u|%u|%u|%s\n",
                    s->service_id, s->pmt_pid, s->video_pid,
                    s->audio_pid, s->name);
        }
    }
    free(result);
    remove("scan.ts");

    jbyteArray out = (*env)->NewByteArray(env, (jsize)used);
    (*env)->SetByteArrayRegion(env, out, 0, (jsize)used, (const jbyte *)list);
    return out;
}

JNIEXPORT void JNICALL
Java_com_yasar_uydutv_MainActivity_setChannel(JNIEnv *env, jclass cls,
        jint service, jint pmt, jint video, jint audio)
{
    usb_dvbs2_engine_set_channel((uint16_t)service, (uint16_t)pmt,
            (uint16_t)video, (uint16_t)audio, 0x1fff, 0, 0);
}

/* Satirlar: sinyal(dB x100), baslangic, bitis, program, sonraki saat,
 * sonraki program. Saatler UTC. */
JNIEXPORT jbyteArray JNICALL
Java_com_yasar_uydutv_MainActivity_getStatus(JNIEnv *env, jclass cls)
{
    usb_dvbs2_engine_status status;
    usb_dvbs2_engine_get_status(&status);

    char out[640];
    int n = snprintf(out, sizeof(out), "%ld\n%s\n%s\n%s\n%s\n%s",
            status.snr_x100, status.now_start, status.now_end,
            status.now_title, status.next_start, status.next_title);
    if (n < 0)
        n = 0;
    if ((size_t)n >= sizeof(out))
        n = sizeof(out) - 1;

    jbyteArray bytes = (*env)->NewByteArray(env, n);
    (*env)->SetByteArrayRegion(env, bytes, 0, n, (const jbyte *)out);
    return bytes;
}
