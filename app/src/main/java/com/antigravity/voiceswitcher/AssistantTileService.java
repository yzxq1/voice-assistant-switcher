package com.antigravity.voiceswitcher;

import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

import java.util.List;

public class AssistantTileService extends TileService {

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTileState();
    }

    @Override
    public void onClick() {
        super.onClick();
        AssistantItem next = AssistantManager.cycleNextAssistant(this);
        if (next != null) {
            Toast.makeText(this, "长按电源键 → " + next.title, Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(this, "切换失败，请打开 AI 语音切换检查权限", Toast.LENGTH_SHORT).show();
        }
        updateTileState();
    }

    private void updateTileState() {
        Tile tile = getQsTile();
        if (tile == null) return;

        List<AssistantItem> list = AssistantManager.loadInstalledAssistants(this);
        AssistantItem cur = AssistantManager.findCurrentAssistant(this, list);

        if (cur != null) {
            tile.setState(Tile.STATE_ACTIVE);
            tile.setLabel(cur.shortName);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("长按电源键");
            }
        } else {
            tile.setState(Tile.STATE_INACTIVE);
            tile.setLabel("AI 语音切换");
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                tile.setSubtitle("点击切换");
            }
        }
        tile.updateTile();
    }
}
