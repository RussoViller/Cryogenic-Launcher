// A conexão da live: limita a velocidade de envio e lê do sistema quanto os pacotes demoram para ir e voltar (ver LivePace.kt).
#include <jni.h>
#include <linux/tcp.h>
#include <netinet/in.h>
#include <stddef.h>
#include <string.h>
#include <sys/socket.h>

#ifndef SO_MAX_PACING_RATE
#define SO_MAX_PACING_RATE 47
#endif
#ifndef TCP_NOTSENT_LOWAT
#define TCP_NOTSENT_LOWAT 25
#endif

// bytesPerSecond: o máximo que sai por segundo, espalhado (o sistema espaça os pacotes). waiting: quanto pode esperar dentro do sistema.
JNIEXPORT jboolean JNICALL
Java_com_russoviller_cryogenic_live_LiveSocketJni_pace(JNIEnv *env, jobject self, jint fd, jint bytesPerSecond, jint waiting) {
    unsigned int rate = (unsigned int) bytesPerSecond;
    int low = waiting;
    setsockopt(fd, IPPROTO_TCP, TCP_NOTSENT_LOWAT, &low, sizeof low);
    return setsockopt(fd, SOL_SOCKET, SO_MAX_PACING_RATE, &rate, sizeof rate) == 0;
}

// out: ida e volta (us), a menor já vista (us), velocidade de entrega (bytes/s, 0 = desconhecida ou foi a live que não tinha o que mandar)
JNIEXPORT jboolean JNICALL
Java_com_russoviller_cryogenic_live_LiveSocketJni_read(JNIEnv *env, jobject self, jint fd, jlongArray out) {
    struct tcp_info info;
    memset(&info, 0, sizeof info);
    socklen_t size = sizeof info;
    if (getsockopt(fd, IPPROTO_TCP, TCP_INFO, &info, &size) != 0) return JNI_FALSE;
    jlong v[3] = {info.tcpi_rtt, 0, 0};
    // sistemas mais antigos devolvem uma estrutura menor: o que falta fica zero
    if (size >= offsetof(struct tcp_info, tcpi_min_rtt) + sizeof info.tcpi_min_rtt) v[1] = info.tcpi_min_rtt == ~0U ? 0 : info.tcpi_min_rtt;
    if (size >= offsetof(struct tcp_info, tcpi_delivery_rate) + sizeof info.tcpi_delivery_rate && !info.tcpi_delivery_rate_app_limited) v[2] = (jlong) info.tcpi_delivery_rate;
    (*env)->SetLongArrayRegion(env, out, 0, 3, v);
    return JNI_TRUE;
}
