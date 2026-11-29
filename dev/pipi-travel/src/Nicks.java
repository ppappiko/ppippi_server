package dev.pipi.travel;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

/**
 * 닉네임 (별빛 섬에서 정한 이름). Server PipiLife sends PIPI_NICKS:&lt;id&gt;=&lt;nick&gt;;... (everyone online who has one) on join and
 * whenever someone sets a nickname. Shown over heads (name tag) and in the party window / party list; commands keep the real id.
 */
final class Nicks {
    private static final String PREFIX = "PIPI_NICKS:";
    private static volatile Map<String, String> nicks = Map.of();

    private Nicks() {}

    /** The nickname for a Minecraft id, or the id itself. */
    static String of(String id) { return id == null ? "" : nicks.getOrDefault(id, id); }
    static boolean has(String id) { return nicks.containsKey(id); }

    static void receive(ClientChatReceivedEvent.System event) {
        String text = event.getMessage().getString();
        if (!text.startsWith(PREFIX)) return;
        event.setCanceled(true);
        Map<String, String> m = new HashMap<>();
        for (String part : text.substring(PREFIX.length()).split(";")) {
            int eq = part.indexOf('=');
            if (eq > 0 && eq < part.length() - 1) m.put(part.substring(0, eq).trim(), part.substring(eq + 1).trim());
        }
        nicks = m;
    }

    /** Over-head name of players: their nickname. */
    static void nameTag(RenderNameTagEvent event) {
        if (!(event.getEntity() instanceof Player p)) return;
        String n = nicks.get(p.getGameProfile().getName());
        if (n != null) event.setContent(Component.literal(n));
    }
}
