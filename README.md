# 推送摄像头或屏幕共享H264数据到socket
## 说明
- 使用https://github.com/qfsun/Jrtplib4Android  
 1、Jrtplib4Android的ssrc写死了为100，需改下源码  
 2、windows系统 ，下载android-ndk-r14b-windows-x86_64  
 3、修改：RtpSender.cpp ，#define SSRC  100 改为生成随机  
 3、在Jrtplib4Android/jrtp/src/main/jni/ 目录下，执行ndk-build  
 3、Jrtplib4Android/jrtp/src/main/libs/ 拷贝到项目使用  
- isScreenShare = true 屏幕共享
