package com.antigravity.voiceswitcher;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Toast;

import java.util.List;

public class QuickSwitchActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        handleIntent(getIntent());
        finish();
    }

    private void handleIntent(Intent intent) {
        if (intent == null) return;
        String targetPkg = intent.getStringExtra("target_pkg");
        List<AssistantItem> all = AssistantManager.loadInstalledAssistants(this);
        if (targetPkg == null || targetPkg.isEmpty()) {
            AssistantItem next = AssistantManager.cycleNextAssistant(this);
            if (next != null) {
                Toast.makeText(this, "长按电源键 → " + next.title, Toast.LENGTH_SHORT).show();
            }
            return;
        }
        for (AssistantItem item : all) {
            if (targetPkg.equals(item.packageName)) {
                AssistantManager.SwitchResult res = AssistantManager.switchToAssistant(this, item);
                Toast.makeText(this, res.message, Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Toast.makeText(this, "未检测到已安装的该语音助手: " + targetPkg, Toast.LENGTH_SHORT).show();
    }
}
