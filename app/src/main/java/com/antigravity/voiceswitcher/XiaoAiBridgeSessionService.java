package com.antigravity.voiceswitcher;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.service.voice.VoiceInteractionSession;
import android.service.voice.VoiceInteractionSessionService;
import android.util.Log;

public class XiaoAiBridgeSessionService extends VoiceInteractionSessionService {
    private static final String TAG = "XiaoAiBridge";

    @Override
    public VoiceInteractionSession onNewSession(Bundle args) {
        return new BridgeSession(this);
    }

    private static class BridgeSession extends VoiceInteractionSession {
        private final Context appContext;

        BridgeSession(Context context) {
            super(context);
            this.appContext = context.getApplicationContext();
        }

        @Override
        public void onCreate() {
            super.onCreate();
            // Keep bridge session completely invisible so no dim/overlay flashes
            setUiEnabled(false);
        }

        @Override
        public void onShow(Bundle args, int showFlags) {
            super.onShow(args, showFlags);
            boolean launched = launchXiaoAi(appContext);
            Log.i(TAG, "Bridge onShow -> launchXiaoAi=" + launched + ", flags=" + showFlags);
            // Release session immediately so XiaoAi owns screen/audio cleanly
            try {
                hide();
            } catch (Throwable ignored) {
            }
            try {
                finish();
            } catch (Throwable ignored) {
            }
        }

        private static boolean launchXiaoAi(Context context) {
            Intent intent = new Intent(Intent.ACTION_ASSIST);
            intent.setClassName(AssistantManager.PKG_XIAOAI, "com.xiaomi.voiceassistant.VoiceService");
            intent.putExtra("voice_assist_start_from_key", "home_search");
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent);
                } else {
                    context.startService(intent);
                }
                return true;
            } catch (Throwable t) {
                Log.w(TAG, "startForegroundService failed, trying startService: " + t.getMessage());
                try {
                    context.startService(intent);
                    return true;
                } catch (Throwable t2) {
                    Log.e(TAG, "startService failed: " + t2.getMessage());
                    return false;
                }
            }
        }
    }
}
