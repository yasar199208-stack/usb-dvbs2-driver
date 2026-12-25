#include <jni.h>
#include <android/log.h>
#include <pthread.h>
#include <stdio.h>
#include <string.h>
#include <unistd.h>

#include "usb_backend.h"
#include "usb_dvbs2_engine.h"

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
