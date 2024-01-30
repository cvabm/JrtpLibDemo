package com.wtoe.test;

import android.app.Activity;
import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.MediaCodec;
import android.media.MediaCodecInfo;
import android.media.MediaCodecList;
import android.media.MediaFormat;
import android.media.projection.MediaProjection;
import android.os.Handler;
import android.util.DisplayMetrics;
import android.util.Log;
import android.view.Surface;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;

import com.wtoe.jrtplib.RtpHandle;
import com.wtoe.jrtplib.RtpListener;
import com.wtoe.osd.YuvOsdUtils;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ScreenHelper implements RtpListener {
    private String TAG;

    private MediaCodec mEncoder;

    //视频数据宽
    private int m_width = 1280;

    //视频数据高
    private int m_height = 720;

    //帧率
    private int m_framerate = 30;

    //比特率
    private int m_biterate = 2 * 1024 * 1024;

    private byte[] sps;
    private byte[] pps;

    //相机ID
    private TextView mTextView;

    private boolean isRunning;

    private long yuvHander = 0;

    private boolean isFirstFrame = true;
    private RtpHandle rtpUtils;
    private long mRtpHandle;
    private MediaProjection mMediaProjection;
    private DisplayMetrics mDisplayMetrics;
    private Surface mSurface;
    private int dpi;
    private VirtualDisplay mVirtualDisplay;
    /**
     * 设置参数
     */
    public ScreenHelper(Activity activity, final MediaProjection mediaProjection, TextView tv_content) {
        mDisplayMetrics = new DisplayMetrics();
        WindowManager windowManager = (WindowManager) activity.getSystemService(Context.WINDOW_SERVICE);
        windowManager.getDefaultDisplay().getMetrics(mDisplayMetrics);
        mMediaProjection = mediaProjection;
        dpi = activity.getResources().getDisplayMetrics().densityDpi;
        this.mTextView = tv_content;
        this.TAG = ScreenHelper.class.getSimpleName();
        initMediaCodec();
        initVirtualDisplay();
        startPreview();
    }

    private void initVirtualDisplay() {
        mVirtualDisplay = mMediaProjection.createVirtualDisplay(TAG + "-display",
            m_width, m_height, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_PUBLIC,
            mSurface, null, null);
        Log.d(TAG, "created virtual display: " + mVirtualDisplay);
    }


    private ExecutorService encodeExecutor = Executors.newSingleThreadExecutor();


    /**
     * 开启预览
     */
    private synchronized void startPreview() {
        if (!isRunning) {
            LogUtil.d(TAG, "startPreview");
            isRunning = true;
            initRtpUtils();
            String pattern = "yyyy-MM-dd HH:mm:ss";//日期格式
            yuvHander = 0;
            yuvHander = YuvOsdUtils.initOsd(20, 50, pattern.length(), m_width, m_height, 0);
        }
    }

    /**
     * 初始化jrtplib
     */
    private void initRtpUtils() {
        new Thread(new Runnable() {
            @Override
            public void run() {
                rtpUtils = new RtpHandle();
                Constants.localPort = rtpUtils.getAvailablePort(Constants.localPort);
                LogUtil.d(TAG, "initRtpUtils  localPort : " + Constants.localPort + "    /  remote :" + Constants.remoteIp + ":" + Constants.remotePort);
                mRtpHandle = rtpUtils.initSendHandle(Constants.localPort, Constants.remoteIp, Constants.remotePort, ScreenHelper.this, 30);
                if (mRtpHandle == 0) {
                    LogUtil.d(TAG, "initRtpUtils error : " + mRtpHandle);
                    rtpUtils = null;
                    return;
                }
                Constants.remotePort += 2;
                Constants.localPort += 2;
                LogUtil.d(TAG, "initRtpUtils ok : " + mRtpHandle);
            }
        }).start();
    }

    private ExecutorService writeExecutor = Executors.newSingleThreadExecutor();

    private MediaCodec.Callback encodeCallback = new MediaCodec.Callback() {
        @Override
        public void onInputBufferAvailable(@NonNull MediaCodec codec, int index) {
//            try {
//                byte[] data = nv12Queue.poll();
//                ByteBuffer inputBuffer = codec.getInputBuffer(index);
//                inputBuffer.clear();
//                if (data != null) {
//                    now = System.nanoTime() / 1000;
//                    inputBuffer.put(data);
//                }
//                codec.queueInputBuffer(index, 0, inputBuffer.position(), now, 0);
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
        }

        @Override
        public void onOutputBufferAvailable(@NonNull MediaCodec codec, int index, @NonNull MediaCodec.BufferInfo info) {
            try {
                //编码器输出缓冲区
                ByteBuffer outputBuffer = codec.getOutputBuffer(index);
                byte[] outData = new byte[info.size];
                outputBuffer.get(outData);
                if (info.flags == MediaCodec.BUFFER_FLAG_CODEC_CONFIG) {
                    findSpsAndPps(outData);
                } else if (info.flags == MediaCodec.BUFFER_FLAG_KEY_FRAME) {
                    LogUtil.e(TAG, "KEY_FRAME !");
                    //是关键帧，发送sps\pps
                    if (!isFirstFrame) {
                        sendData(sps, true);
                        sendData(pps, true);
                    }
                    isFirstFrame = false;
                }
                if (isFirstFrame) {
                    sendData(sps, true);
                    sendData(pps, true);
                } else {
                    sendData(outData, false);
                }
                codec.releaseOutputBuffer(index, false);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }

        @Override
        public void onError(@NonNull MediaCodec codec, @NonNull MediaCodec.CodecException e) {
            Log.e(TAG, "Output onError !");
        }

        @Override
        public void onOutputFormatChanged(@NonNull MediaCodec codec, @NonNull MediaFormat format) {
            Log.e(TAG, "onOutputFormatChanged !");
        }
    };

    private void findSpsAndPps(byte[] config) {
        int spsEnd = 1;
        for (int i = 4; i < config.length - 4; i++) {
            if (config[i] == 0X00 && config[i + 1] == 0X00 && config[i + 2] == 0X00 && config[i + 3] == 0X01) {
                spsEnd = i - 1;
                break;
            }
        }
        sps = new byte[spsEnd - 3];
        pps = new byte[config.length - spsEnd - 5];
        System.arraycopy(config, 4, sps, 0, spsEnd - 3);
        System.arraycopy(config, spsEnd + 5, pps, 0, config.length - spsEnd - 5);
    }

    /**
     * 将每帧进行分包并发送数据
     *
     * @param h264Data
     */
    private void sendData(final byte[] h264Data, final boolean isSpsOrPps) {

        Log.d(TAG, "sendData: " + isSpsOrPps);
        if (writeExecutor != null && !writeExecutor.isShutdown()) {
            writeExecutor.execute(new Runnable() {
                @Override
                public void run() {
                    if (rtpUtils != null) {
                        rtpUtils.sendByte(mRtpHandle, h264Data, h264Data.length, isSpsOrPps, false, 0);
                    }
                }
            });
        }
    }

    /**
     * 初始化 MediaCodec 编码器
     */
    private void initMediaCodec() {
        try {
            LogUtil.d(TAG, "initMediaCodec");
            String mimeType = "video/avc";
            int numCodecs = MediaCodecList.getCodecCount();
            MediaCodecInfo codecInfo = null;
            for (int i = 0; i < numCodecs && codecInfo == null; i++) {
                MediaCodecInfo info = MediaCodecList.getCodecInfoAt(i);
                if (!info.isEncoder()) {
                    continue;
                }
                String[] types = info.getSupportedTypes();
                boolean found = false;
                for (int j = 0; j < types.length && !found; j++) {
                    if (types[j].equals(mimeType)) {
                        found = true;
                    }
                }
                if (!found)
                    continue;
                codecInfo = info;
            }
            if (codecInfo == null) {
                return;
            }

            MediaFormat format = MediaFormat.createVideoFormat("video/avc", m_width, m_height);
            format.setInteger(MediaFormat.KEY_COLOR_FORMAT,
                MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface); //颜色格式
            format.setInteger(MediaFormat.KEY_BIT_RATE, m_biterate); //码流
            format.setInteger(MediaFormat.KEY_FRAME_RATE, m_framerate); //帧数
            format.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1); // 关键帧 5秒
            mEncoder = MediaCodec.createEncoderByType("video/avc");
            mEncoder.setCallback(encodeCallback);
            mEncoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            mSurface = mEncoder.createInputSurface();
            mEncoder.start();
        } catch (IOException e) {
            e.printStackTrace();
        }
    }


    /**
     * 销毁Camera
     */
    private synchronized void destroyCamera() {
        LogUtil.e(TAG, "--destroyCamera--\r\n");
        try {
            if (encodeExecutor != null) {
                encodeExecutor.shutdown();
            }
            if (writeExecutor != null) {
                writeExecutor.shutdown();
            }
            if (rtpUtils != null) {
                rtpUtils.finiHandle(mRtpHandle);
                rtpUtils = null;
                mRtpHandle = 0;
            }
            if (yuvHander != 0) {
                YuvOsdUtils.releaseOsd(yuvHander);
                yuvHander = 0;
            }
            isRunning = false;
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /**
     * 释放资源
     */
    public void onDestroy() {
        destroyCamera();
        try {
            if (mEncoder != null) {
                mEncoder.stop();
                mEncoder.release();
                mEncoder = null;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public void receiveRtpData(byte[] rtp_data, int pkg_size, boolean isMarker, long lastTime) {
        System.out.println("收到 【RTP】" + Arrays.toString(rtp_data));
    }

    @Override
    public void receiveRtcpData(String remote_ip) {
        System.out.println("收到 【RTCP】 " + " IP:" + remote_ip);
        addDataToText("收到 【RTCP】 " + " IP:" + remote_ip);
    }

    @Override
    public void receiveBye(String remote_ip) {
        System.out.println("收到 【BYE】 " + " IP:" + remote_ip);
        addDataToText("收到 【BYE】 " + " IP:" + remote_ip);
    }

    private Handler mHandler = new Handler();

    private void addDataToText(final String s) {
        if (mTextView != null) {
            mHandler.post(new Runnable() {
                @Override
                public void run() {
                    CharSequence last = mTextView.getText().toString().trim();
                    StringBuffer buffer = new StringBuffer(last);
                    buffer.append("\r\n");
                    buffer.append(System.currentTimeMillis());
                    buffer.append(" - ");
                    buffer.append(s);
                    mTextView.setText(buffer.toString());

                    int scrollAmount = mTextView.getLayout().getLineTop(mTextView.getLineCount())
                        - mTextView.getHeight();
                    if (scrollAmount > 0) {
                        mTextView.scrollTo(0, scrollAmount);
                    } else {
                        mTextView.scrollTo(0, 0);
                    }
                }
            });
        }
    }
}
