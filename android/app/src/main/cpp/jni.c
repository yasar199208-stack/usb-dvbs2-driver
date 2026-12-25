#include <jni.h>
#include <android/log.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

#include "usb_backend.h"
#include "usb_dvbs2_engine.h"
#include "avl62x1.h"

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

/* Canak gerilimini kontrol eden iki cikis */
#define LNB_ENABLE_REG 0x12000cu
#define LNB_SELECT_REG 0x120008u

/* Dikey (13 V) icin denenecek degerler: {enable, select} */
static const uint32_t v_modes[][2] = {
    {0, 1}, {1, 2}, {0, 2}, {1, 0}, {0, 0}
};
#define V_MODE_COUNT ((int)(sizeof(v_modes) / sizeof(v_modes[0])))
static int v_mode = 0;

/* Surucunun gerilim fonksiyonunun yerine gecer (CMakeLists: --wrap) */
int __wrap_avl62x1_set_lnb_voltage(it9300 *bridge, uint8_t addr,
        unsigned volts)
{
    uint32_t enable = 0, select = 0;
    if (volts == 18) {
        enable = 1;
        select = 1;
    } else if (volts == 13) {
        enable = v_modes[v_mode][0];
        select = v_modes[v_mode][1];
    } else if (volts != 0) {
        return -1;
    }
    int rc = avl62x1_write32(bridge, addr, LNB_ENABLE_REG, enable);
    if (rc != 0)
        return rc;
    return avl62x1_write32(bridge, addr, LNB_SELECT_REG, select);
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
    config.udp_port = 5560;

    int result = usb_dvbs2_engine_open(&config, &host);
    add_line(result == 0 ? "\nTUNER HAZIR!\n" : "\nTuner hazirlanamadi.\n");

    pthread_mutex_lock(&lock);
    jstring out = (*env)->NewStringUTF(env, text);
    pthread_mutex_unlock(&lock);
    return out;
}

JNIEXPORT jstring JNICALL
Java_com_yasar_uydutv_MainActivity_tune(JNIEnv *env, jclass cls,
        jint frequency, jint symbolRate, jboolean horizontal)
{
    char line[256];
    usb_dvbs2_engine_status status;

    pthread_mutex_lock(&lock);
    text[0] = '\0';
    pthread_mutex_unlock(&lock);

    snprintf(line, sizeof(line), "Frekans: %d %s %d\n",
            (int)frequency, horizontal ? "H" : "V", (int)symbolRate);
    add_line(line);

    /* Yatay: tek deneme. Dikey: calisan ayar bulunana kadar dene. */
    int tries = horizontal ? 1 : V_MODE_COUNT;
    int first = v_mode;
    int result = -1;
    for (int i = 0; i < tries && result != 0; i++) {
        if (!horizontal) {
            v_mode = (first + i) % V_MODE_COUNT;
            snprintf(line, sizeof(line), "\n--- Dikey ayar %d deneniyor ---\n",
                    v_mode + 1);
            add_line(line);
        }

        result = usb_dvbs2_engine_tune_rf((uint32_t)frequency,
                (uint32_t)symbolRate, horizontal ? 1 : 0, 0);

        if (result == 0) {
            usb_dvbs2_engine_get_status(&status);
            snprintf(line, sizeof(line),
                    "\nKILITLENDI!\nSinyal kalitesi: %.1f dB\n",
                    status.snr_x100 / 100.0);
            add_line(line);
            if (!horizontal) {
                snprintf(line, sizeof(line), "Calisan dikey ayar: %d\n",
                        v_mode + 1);
                add_line(line);
            }
        }
    }
    if (!horizontal && result != 0)
        v_mode = first;
    if (result != 0)
        add_line("\nSinyal yok.\n");

    pthread_mutex_lock(&lock);
    jstring out = (*env)->NewStringUTF(env, text);
    pthread_mutex_unlock(&lock);
    return out;
}
