package dev.pipi.facilities;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * 배경음악 리소스팩 자동 적용: when the player has put the PipiBGM pack (folder or zip named PipiBGM...) into their own
 * resourcepacks folder, it is switched on the first time the title screen opens - no trip to the resource pack menu. The pack
 * itself never ships with the mod (the music in it is the player's own copy). Done once per pack: if the player switches it
 * off afterwards it stays off (marker in config/pipifacilities-bgm-auto.txt).
 */
@EventBusSubscriber(modid = "pipifacilities", value = Dist.CLIENT)
public final class BgmPackAuto {
    private static boolean checked;

    private BgmPackAuto() {}

    @SubscribeEvent
    public static void opening(ScreenEvent.Opening event) {
        if (checked || !(event.getNewScreen() instanceof TitleScreen)) return;
        checked = true;
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> apply(mc));
    }

    private static void apply(Minecraft mc) {
        try {
            var repo = mc.getResourcePackRepository();
            repo.reload();
            String id = null;
            for (String s : repo.getAvailableIds()) if (s.toLowerCase().startsWith("file/pipibgm")) { id = s; break; }
            if (id == null) return;   // no pack: the mod's placeholder tracks play
            Path marker = mc.gameDirectory.toPath().resolve("config").resolve("pipifacilities-bgm-auto.txt");
            List<String> seen = Files.exists(marker) ? Files.readAllLines(marker) : List.of();
            if (seen.contains(id)) return;   // already switched on once (the player may have turned it off on purpose)
            if (!repo.getSelectedIds().contains(id)) {
                List<String> sel = new ArrayList<>(repo.getSelectedIds());
                sel.add(id);   // last = on top, so it overrides the mod's placeholder music
                repo.setSelected(sel);
                mc.options.updateResourcePacks(repo);   // saves options.txt and reloads resources
            }
            Files.createDirectories(marker.getParent());
            List<String> out = new ArrayList<>(seen);
            out.add(id);
            Files.write(marker, out);
        } catch (Exception ignored) { }
    }
}
