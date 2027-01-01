package com.antigravity.voiceswitcher;

import android.service.voice.VoiceInteractionService;

/**
 * Lightweight VoiceInteractionService bridge that allows Super XiaoAi to work
 * over the exact same AOSP power-button channel (power_button_long_press=5,
 * long_press_power_key=launch_google_search) as Gemini, ChatGPT, Perplexity,
 * and Meta AI — with 100% Zero-Root instant hot switching.
 */
public class XiaoAiBridgeVoiceService extends VoiceInteractionService {
}
