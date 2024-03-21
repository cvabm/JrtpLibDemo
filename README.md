# 推送摄像头或屏幕共享H264数据到socket
## 说明
- 使用https://github.com/qfsun/Jrtplib4Android  
 1、Jrtplib4Android的ssrc写死了为100，需改下源码  
 2、windows系统 ，下载android-ndk-r14b-windows-x86_64  
 3、修改：RtpSender.cpp ，#define SSRC  100 改为生成随机  
 3、在Jrtplib4Android/jrtp/src/main/jni/ 目录下，执行ndk-build  
 3、Jrtplib4Android/jrtp/src/main/libs/ 拷贝到项目使用  
- isScreenShare = true 屏幕共享
## ssrc
```
#include <random>

uint32_t generateSSRC() {
    // 使用随机数生成器生成随机的 32 位无符号整数作为 SSRC
    std::random_device rd;
    std::mt19937 gen(rd());
    std::uniform_int_distribution<uint32_t> dis(0, UINT32_MAX);
    return dis(gen);
}

sessparams.SetUsePredefinedSSRC(false);  //设置使用预先定义的SSRC
sessparams.SetOwnTimestampUnit(1.0 / 90000.0); /* 设置采样间隔 */
sessparams.SetAcceptOwnPackets(false);   //接收自己发送的数据包
uint32_t ssrc = generateSSRC();
sessparams.SetPredefinedSSRC(ssrc);   
```
## JNI DETECTED ERROR IN APPLICATION: use of deleted global reference 0xbf2eee3a
查看/doc/RtpSender.cpp
```
// 全局变量
jobject _globalObj = NULL;

// 在方法中创建全局引用
void myMethod(JNIEnv *env, jobject obj) {
    _globalObj = env->NewGlobalRef(obj);
}

// 释放全局引用
void releaseGlobalRef(JNIEnv *env) {
    if (_globalObj != NULL) {
        env->DeleteGlobalRef(_globalObj);
        _globalObj = NULL;
    }
}

```
