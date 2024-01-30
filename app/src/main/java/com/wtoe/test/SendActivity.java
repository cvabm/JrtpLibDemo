package com.wtoe.test;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.hardware.Camera;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.SurfaceView;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.AppCompatEditText;

import com.example.gsyvideoplayer.R;

import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.Collections;
import java.util.List;

public class SendActivity extends AppCompatActivity {

    //    private CameraHelper helperRtpTestBack;
    private CameraHelper helperRtpTestFront;

    private ScreenHelper screenHelper;

    private SurfaceView sv_camera_front;
    private SurfaceView sv_camera_back;
    private AppCompatEditText editText;
    private Button btn;
    private TextView tv_content;

    private SharedPreferences sp;
    private static final String TAG = "ljg";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_send);
        initView();
        initListener();

        String localIpAddress = getLocalIpAddress();
        Log.d(TAG, "onCreate: ");
    }

    public static String getLocalIpAddress() {
        try {
            List<NetworkInterface> interfaces = Collections.list(NetworkInterface.getNetworkInterfaces());
            for (NetworkInterface intf : interfaces) {
                List<InetAddress> addrs = Collections.list(intf.getInetAddresses());
                for (InetAddress addr : addrs) {
                    if (!addr.isLoopbackAddress() && !addr.getHostAddress().contains(":")) {
                        return addr.getHostAddress();
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    private void initView() {
        sv_camera_front = findViewById(R.id.sv_camera_front);
        sv_camera_back = findViewById(R.id.sv_camera_back);
        editText = findViewById(R.id.et_dest);
        btn = findViewById(R.id.btn_start);
        tv_content = findViewById(R.id.tv_content);
        sv_camera_front.setKeepScreenOn(true);
        if (sp == null) {
            sp = getPreferences(MODE_PRIVATE);
            String ip = sp.getString("ip", "");
            if (!ip.isEmpty()) {
                editText.setText(ip);
            }
        }
    }

    private void initListener() {
        btn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (btn.getText().equals("开始")) {
                    try {
                        String s = editText.getText().toString().trim();
                        if (!s.isEmpty()) {
                            String tmp[] = s.split(":");
                            Constants.remoteIp = tmp[0];
                            Constants.remotePort = Integer.parseInt(tmp[1]);
                        }
                        if (sp == null) {
                            sp = getPreferences(MODE_PRIVATE);
                        }
                        SharedPreferences.Editor edit = sp.edit();
                        edit.putString("ip", s);
                        edit.commit();
                    } catch (Exception e) {
                        e.printStackTrace();
                        return;
                    }
                    btn.setText("停止");
                    initData();
                } else if (btn.getText().equals("停止")) {
                    btn.setText("开始");
                    fini();
                }
            }
        });
    }

    boolean isScreenShare = false;

    private void initData() {
        if (isScreenShare) {
            startShare();
        } else {
            helperRtpTestFront = new CameraHelper(this, sv_camera_front, Camera.CameraInfo.CAMERA_FACING_FRONT, tv_content);
        }
//        screenHelper = new ScreenHelper(this, sv_camera_front, Camera.CameraInfo.CAMERA_FACING_FRONT, tv_content);
//        SystemClock.sleep(2000);
//        helperRtpTestBack = new CameraHelper(this, sv_camera_back, Camera.CameraInfo.CAMERA_FACING_BACK, tv_content);
    }

    private void fini() {
        if (helperRtpTestFront != null) {
            helperRtpTestFront.onDestroy();
            helperRtpTestFront = null;
        }
        if (screenHelper != null) {
            screenHelper.onDestroy();
            screenHelper = null;
        }
//        if (helperRtpTestBack != null) {
//            helperRtpTestBack.onDestroy();
//            helperRtpTestBack = null;
//        }
    }

    @Override
    protected void onDestroy() {
        fini();
        super.onDestroy();
    }

    boolean isStart = true;
    MediaProjectionManager mediaProjectionManager;

    private void startShare() {
        if (isStart) {
            requestCapturePermission();
        } else {
//            stopScreenShareServer();
        }
    }

    private void requestCapturePermission() {
        if (Build.VERSION.SDK_INT > Build.VERSION_CODES.LOLLIPOP) {
            //5.0 之后才允许使用屏幕截图
            mediaProjectionManager = (MediaProjectionManager) getSystemService(Context.MEDIA_PROJECTION_SERVICE);
            startActivityForResult(mediaProjectionManager.createScreenCaptureIntent(),
                111);
        } else {
            Toast.makeText(this, "系统版本低于5.0!", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        switch (requestCode) {
            case 111:
                if (resultCode == Activity.RESULT_OK && data != null) {
                    MediaProjection mediaProjection = mediaProjectionManager.getMediaProjection(resultCode, data);
                    screenHelper = new ScreenHelper(this, mediaProjection, tv_content);
                }
                break;
        }
    }
}
