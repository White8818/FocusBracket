package com.obsidium.focusbracket;

import android.hardware.Camera;
import android.os.Bundle;
import android.os.Handler;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.github.ma1co.pmcademo.app.BaseActivity;
import com.sony.scalar.hardware.CameraEx;
import com.sony.scalar.sysutil.ScalarProperties;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedList;

public class FocusActivity extends BaseActivity implements SurfaceHolder.Callback, CameraEx.ShutterListener
{
    private static final int COUNTDOWN_SECONDS = 5;

    private SurfaceHolder       m_surfaceHolder;
    private CameraEx            m_camera;
    private CameraEx.AutoPictureReviewControl m_autoReviewControl;
    private int                 m_pictureReviewTime;

    private Handler             m_handler = new Handler();

    private FocusScaleView      m_focusScaleView;
    private LinearLayout        m_lFocusScale;
    private TextView            m_tvMsg;
    private TextView            m_tvInstructions;

    enum State { error, setMin, setMax, setNumPics, shoot }
    private State               m_state = State.setMin;

    private int                 m_minFocus;
    private int                 m_maxFocus;
    private int                 m_curFocus;
    private int                 m_focusBeforeDrive;

    private ArrayList<Integer>  m_pictureCounts;
    private int                 m_pictureCountIndex;

    private LinkedList<Integer> m_focusQueue;
    private boolean             m_waitingForFocus;

    private int                 m_countdown;
    private final Runnable      m_countDownRunnable = new Runnable()
    {
        @Override
        public void run()
        {
            if (--m_countdown > 0)
            {
                m_tvMsg.setText(String.format("%d 秒后开始...", m_countdown));
                m_handler.postDelayed(this, 1000);
            }
            else
            {
                m_tvMsg.setVisibility(View.GONE);
                startShooting();
            }
        }
    };

    private final Runnable      m_checkFocusRunnable = new Runnable()
    {
        @Override
        public void run()
        {
            if (m_waitingForFocus && m_focusBeforeDrive == m_curFocus)
                focus();
        }
    };

    // 内置图标资源
    private static final int p_16_dd_parts_rec_focuscontrol_near = 0x01080ddd;
    private static final int p_16_dd_parts_rec_focuscontrol_far = 0x010807f9;

    @Override
    protected void onCreate(Bundle savedInstanceState)
    {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_focus);

        if (!(Thread.getDefaultUncaughtExceptionHandler() instanceof CustomExceptionHandler))
            Thread.setDefaultUncaughtExceptionHandler(new CustomExceptionHandler());

        SurfaceView surfaceView = (SurfaceView) findViewById(R.id.surfaceView);
        m_surfaceHolder = surfaceView.getHolder();
        m_surfaceHolder.setType(SurfaceHolder.SURFACE_TYPE_PUSH_BUFFERS);

        m_focusScaleView = (FocusScaleView)findViewById(R.id.vFocusScale);

        m_lFocusScale = (LinearLayout)findViewById(R.id.lFocusScale);

        m_tvMsg = (TextView)findViewById(R.id.tvMsg);
        m_tvInstructions = (TextView)findViewById(R.id.tvInstructions);
    }

    @Override
    protected void onResume()
    {
        super.onResume();
        m_camera = CameraEx.open(0, null);
        m_surfaceHolder.addCallback(this);
        m_autoReviewControl = new CameraEx.AutoPictureReviewControl();
        m_camera.setAutoPictureReviewControl(m_autoReviewControl);

        //noinspection ResourceType
        ((ImageView)findViewById(R.id.ivRight)).setImageResource(p_16_dd_parts_rec_focuscontrol_far);
        //noinspection ResourceType
        ((ImageView)findViewById(R.id.ivLeft)).setImageResource(p_16_dd_parts_rec_focuscontrol_near);

        m_camera.setShutterListener(this);

        m_camera.setFocusDriveListener(new CameraEx.FocusDriveListener()
        {
            @Override
            public void onChanged(CameraEx.FocusPosition focusPosition, CameraEx cameraEx)
            {
                Logger.info("FocusDriveListener: currentPosition " + focusPosition.currentPosition);
                m_handler.removeCallbacks(m_checkFocusRunnable);
                m_focusScaleView.setMaxPosition(focusPosition.maxPosition);
                m_focusScaleView.setCurPosition(focusPosition.currentPosition);
                m_curFocus = focusPosition.currentPosition;
                if (m_waitingForFocus)
                {
                    if (m_curFocus == m_focusQueue.getFirst())
                    {
                        // 已对焦，拍照
                        Logger.info("Taking picture (FocusDriveListener)");
                        takePicture();
                    }
                    else
                        focus();
                }
            }
        });

        setDefaults();
        setState(State.setMin);
    }

    // CameraEx.ShutterListener
    @Override
    public void onShutter(int i, CameraEx cameraEx)
    {
        // i：0 = 成功，1 = 取消，2 = 错误
        Logger.info("onShutter (i " + i + ")");
        m_camera.cancelTakePicture();
        if (i == 0)
        {
            m_focusQueue.removeFirst();
            if (m_focusQueue.isEmpty())
            {
                m_tvMsg.setText("\uE013 完成！");
                m_tvMsg.setVisibility(View.VISIBLE);
                m_tvInstructions.setText("按 \uE04C 重新开始...");
                m_tvInstructions.setVisibility(View.VISIBLE);
            }
            else
            {
                // 移动到下一个对焦位置
                startFocusing();
            }
        }
    }

    private void takePicture()
    {
        m_tvMsg.setVisibility(View.GONE);
        m_tvInstructions.setVisibility(View.GONE);
        m_waitingForFocus = false;
        m_camera.burstableTakePicture();
    }

    private void focus()
    {
        final int nextFocus = m_focusQueue.getFirst();
        m_focusBeforeDrive = m_curFocus;
        if (m_curFocus == nextFocus)
        {
            Logger.info("Taking picture (focus)");
            takePicture();
        }
        else
        {
            final int absDiff = Math.abs(m_curFocus - nextFocus);
            final int speed;
            if (absDiff > 25)
                speed = 4;
            else if (absDiff > 20)
                speed = 3;
            else if (absDiff > 15)
                speed = 2;
            else
                speed = 1;
            Logger.info("Starting focus drive (speed " + speed + ")");
            m_camera.startOneShotFocusDrive(m_curFocus < nextFocus ? CameraEx.FOCUS_DRIVE_DIRECTION_FAR : CameraEx.FOCUS_DRIVE_DIRECTION_NEAR, speed);
            // startOneShotFocusDrive 不一定会触发 FocusDriveListener
            m_handler.postDelayed(m_checkFocusRunnable, 50);
        }
    }

    private void startFocusing()
    {
        m_waitingForFocus = true;
        m_tvMsg.setText("正在对焦...");
        m_tvMsg.setVisibility(View.VISIBLE);
        m_tvInstructions.setText(String.format("剩余 %d 张", m_focusQueue.size()));
        m_tvInstructions.setVisibility(View.VISIBLE);
        focus();
    }

    private void startShooting()
    {
        m_tvMsg.setVisibility(View.GONE);
        startFocusing();
    }

    private void initFocusQueue()
    {
        m_focusQueue = new LinkedList<Integer>();
        final int focusDiff = m_maxFocus - m_minFocus;
        final int pictureCount = m_pictureCounts.get(m_pictureCountIndex);
        final int step = (int)((float)focusDiff / (float)(pictureCount - 1));
        for (int i = 0, focus = m_minFocus; i < pictureCount; ++i, focus += step)
            m_focusQueue.addFirst(focus);
    }

    private void initPictureCounts()
    {
        m_pictureCounts = new ArrayList<Integer>();
        final int focusDiff = m_maxFocus - m_minFocus;
        int lastStep = 0;
        for (int i = 3; i < focusDiff; ++i)
        {
            final int step = (int)((float)focusDiff / (float)(i - 1));
            if (step > 1 && step != lastStep)
            {
                m_pictureCounts.add(i);
                lastStep = step;
            }
        }
        m_pictureCounts.add(focusDiff);
        m_pictureCountIndex = 0;
    }

    private void updatePictureCountMsg()
    {
        m_tvMsg.setText(String.valueOf(m_pictureCounts.get(m_pictureCountIndex)));
    }

    private void initControlsFromState()
    {
        switch (m_state)
        {
            case setMin:
                m_tvMsg.setVisibility(View.GONE);
                m_lFocusScale.setVisibility(View.VISIBLE);
                m_focusScaleView.setMinPosition(0);
                m_tvInstructions.setVisibility(View.VISIBLE);
                m_tvInstructions.setText("将焦点调至最近处，按 \uE04C 确认");
                break;
            case setMax:
                m_tvInstructions.setText("将焦点调至最远处，按 \uE04C 确认");
                break;
            case setNumPics:
                m_tvInstructions.setText("转动控制转盘选择拍摄张数，按 \uE04C 确认");
                m_tvMsg.setVisibility(View.VISIBLE);
                m_lFocusScale.setVisibility(View.GONE);
                break;
            case shoot:
                m_tvMsg.setVisibility(View.VISIBLE);
                m_tvMsg.setText(String.format("%d 秒后开始...", m_countdown));
                m_tvInstructions.setVisibility(View.GONE);
                break;
        }
    }

    /*
        设置相机默认参数（手动模式、单张拍摄、手动对焦、照片回放）
     */
    private void setDefaults()
    {
        final Camera.Parameters params = m_camera.createEmptyParameters();
        final CameraEx.ParametersModifier modifier = m_camera.createParametersModifier(params);
        params.setSceneMode(CameraEx.ParametersModifier.SCENE_MODE_MANUAL_EXPOSURE);
        modifier.setDriveMode(CameraEx.ParametersModifier.DRIVE_MODE_SINGLE);
        params.setFocusMode(CameraEx.ParametersModifier.FOCUS_MODE_MANUAL);
        modifier.setSelfTimer(0);
        m_camera.getNormalCamera().setParameters(params);

        /*
            在 ILCE-5100 上 modifier.isFocusDriveSupported() 返回 false，但对焦驱动实际可用...
            SmartRemote 是这样检测的：
         */
        final String platformVersion = ScalarProperties.getString(ScalarProperties.PROP_VERSION_PLATFORM);
        if (platformVersion != null)
        {
            final String[] split = platformVersion.split("\\Q.\\E");
            if (split.length >= 2)
            {
                if (Integer.parseInt(split[1]) < 3)
                {
                    m_state = State.error;
                    m_tvMsg.setVisibility(View.VISIBLE);
                    m_tvMsg.setText("错误：相机不支持对焦驱动");
                }
            }
        }

        // 关闭照片回放
        m_pictureReviewTime = m_autoReviewControl.getPictureReviewTime();
        m_autoReviewControl.setPictureReviewTime(0);
    }

    private void abortShooting()
    {
        m_waitingForFocus = false;
        m_handler.removeCallbacks(m_checkFocusRunnable);
        m_handler.removeCallbacks(m_countDownRunnable);
        m_focusQueue = null;
        m_pictureCounts = null;
    }

    private void setState(State state)
    {
        m_state = state;
        switch (m_state)
        {
            case setMin:
                m_minFocus = 0;
                break;
            case setMax:
                m_maxFocus = 0;
                break;
            case setNumPics:
                initPictureCounts();
                updatePictureCountMsg();
                break;
            case shoot:
                initFocusQueue();
                m_countdown = COUNTDOWN_SECONDS;
                m_handler.postDelayed(m_countDownRunnable, 1000);
                break;
        }
        initControlsFromState();
    }

    /** 调整候选张数的下标，delta 为 +1 / -1；只在选张数阶段生效。 */
    private void changePictureCount(int delta)
    {
        if (m_state != State.setNumPics || m_pictureCounts == null)
            return;
        final int index = m_pictureCountIndex + delta;
        if (index < 0 || index >= m_pictureCounts.size())
            return;
        m_pictureCountIndex = index;
        updatePictureCountMsg();
    }

    // 上拨轮（机身顶部蓝圈拨轮）：不再用于调整张数
    @Override
    protected boolean onUpperDialChanged(int value)
    {
        return true;
    }

    // 控制转盘（机身背面红圈转盘）：转动时调整拍摄张数
    @Override
    protected boolean onLowerDialChanged(int value)
    {
        if (m_state == State.setNumPics)
            changePictureCount(value < 0 ? -1 : 1);
        return true;
    }

    // 兜底：控制转盘在某些固件上若被上报为上下方向键，同样可以调整张数
    @Override
    protected boolean onUpKeyDown()
    {
        if (m_state == State.setNumPics)
        {
            changePictureCount(1);
            return true;
        }
        return super.onUpKeyDown();
    }

    @Override
    protected boolean onDownKeyDown()
    {
        if (m_state == State.setNumPics)
        {
            changePictureCount(-1);
            return true;
        }
        return super.onDownKeyDown();
    }


    @Override
    protected boolean onEnterKeyUp() {
        return true;
    }

    @Override
    protected boolean onEnterKeyDown()
    {
        // 不要使用 onEnterKeyUp —— 启动应用时有时会收到 onEnterKeyUp 事件
        switch (m_state)
        {
            case setMin:
                m_minFocus = m_curFocus;
                m_focusScaleView.setMinPosition(m_curFocus);
                setState(State.setMax);
                break;
            case setMax:
                if (m_curFocus > m_minFocus)
                {
                    m_maxFocus = m_curFocus;
                    setState(State.setNumPics);
                }
                break;
            case setNumPics:
                setState(State.shoot);
                break;
            case shoot:
                abortShooting();
                setState(State.setMin);
                break;
        }
        return true;
    }

    @Override
    protected boolean onMenuKeyUp()
    {
        onBackPressed();
        return true;
    }

    @Override
    protected void onPause()
    {
        super.onPause();

        abortShooting();

        m_surfaceHolder.removeCallback(this);
        m_autoReviewControl.setPictureReviewTime(m_pictureReviewTime);
        m_camera.setAutoPictureReviewControl(null);
        m_autoReviewControl = null;
        m_camera.getNormalCamera().stopPreview();
        m_camera.release();
        m_camera = null;
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder)
    {
        try
        {
            Camera cam = m_camera.getNormalCamera();
            cam.setPreviewDisplay(holder);
            cam.startPreview();
        }
        catch (IOException e)
        {
        }
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {}

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {}

    @Override
    protected void setColorDepth(boolean highQuality)
    {
        super.setColorDepth(false);
    }
}
