cmake_minimum_required(VERSION 3.22.1)
project(uydutv C)

set(CMAKE_C_STANDARD 11)

# libusb derleme sirasinda indirilir
include(FetchContent)
FetchContent_Declare(libusb
    GIT_REPOSITORY https://github.com/libusb/libusb.git
    GIT_TAG v1.0.29)
FetchContent_MakeAvailable(libusb)

set(USB ${libusb_SOURCE_DIR}/libusb)
# Deponun kok klasoru
set(ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../../../../..)

add_library(uydutv SHARED
    jni.c

    ${USB}/core.c
    ${USB}/descriptor.c
    ${USB}/hotplug.c
    ${USB}/io.c
    ${USB}/sync.c
    ${USB}/strerror.c
    ${USB}/os/linux_usbfs.c
    ${USB}/os/events_posix.c
    ${USB}/os/threads_posix.c
    ${USB}/os/linux_netlink.c

    ${ROOT}/core/dtv_platform.c
    ${ROOT}/core/dtv_net.c
    ${ROOT}/core/dtv_ipc.c
    ${ROOT}/core/dtv_sha256.c
    ${ROOT}/core/usb_backend.c
    ${ROOT}/core/dtv_thread.c
    ${ROOT}/core/firmware_verify.c
    ${ROOT}/core/hardware_profile.c
    ${ROOT}/core/it9300.c
    ${ROOT}/core/avl62x1.c
    ${ROOT}/core/rda5815m.c
    ${ROOT}/core/ts_services.c
    ${ROOT}/core/ts_epg.c
    ${ROOT}/core/dvb_text.c
    ${ROOT}/core/dtv_camd_disabled.c

    ${ROOT}/engine/usb_dvbs2_engine.c
    ${ROOT}/engine/ts_udp.c
    ${ROOT}/engine/tool_util.c)

target_include_directories(uydutv PRIVATE
    ${libusb_SOURCE_DIR}/android
    ${USB}
    ${USB}/os
    ${ROOT}/core
    ${ROOT}/engine)

target_compile_definitions(uydutv PRIVATE _GNU_SOURCE)

find_library(LOG_LIB log)
target_link_libraries(uydutv ${LOG_LIB})

target_link_options(uydutv PRIVATE "-Wl,--wrap=avl62x1_set_lnb_voltage")
