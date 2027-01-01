package com.antigravity.voiceswitcher;

import android.content.Intent;
import android.speech.RecognitionService;

public class XiaoAiBridgeRecognitionService extends RecognitionService {
    @Override
    protected void onStartListening(Intent recognizerIntent, Callback listener) {
        try {
            listener.endOfSpeech();
        } catch (Throwable ignored) {
        }
    }

    @Override
    protected void onCancel(Callback listener) {
    }

    @Override
    protected void onStopListening(Callback listener) {
    }
}
