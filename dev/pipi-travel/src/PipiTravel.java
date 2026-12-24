package dev.pipi.travel;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

@Mod(value = "pipitravel", dist = Dist.CLIENT)
public final class PipiTravel {
    public PipiTravel(IEventBus bus) {
        bus.addListener(this::registerHud);
        bus.addListener((net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent e) -> { e.register(WarpScreen.VIEW_KEY); e.register(EscapeKey.KEY); e.register(HudInfo.OBJECTIVE_KEY); e.register(RaidHud.YES_KEY); e.register(RaidHud.NO_KEY); e.register(PartyHud.TOGGLE_KEY); e.register(MountKey.KEY); e.register(QuestScreen.KEY); });
        NeoForge.EVENT_BUS.addListener(WarpScreen::keyTick);
        bus.addListener(ArmorIcons::register);
        bus.addListener(AccessoryLayer::addLayers);
        bus.addListener(PipiArmor::registerReload);
        NeoForge.EVENT_BUS.addListener(CombatBar::receiveCooldown);
        NeoForge.EVENT_BUS.addListener(CombatBar::layerPre);
        NeoForge.EVENT_BUS.addListener(HudBar::receive);
        NeoForge.EVENT_BUS.addListener(EssenceHud::receive);   // 아함카라 1관문 소원의 정수
        NeoForge.EVENT_BUS.addListener(EssenceHud::layerPre);
        NeoForge.EVENT_BUS.addListener(ChargeOverlay::receive);
        NeoForge.EVENT_BUS.addListener(UltBanner::receive);
        NeoForge.EVENT_BUS.addListener(UpgradeFx::receive);
        NeoForge.EVENT_BUS.addListener(CastAnim::receive);
        NeoForge.EVENT_BUS.addListener(CastAnim::hand);
        NeoForge.EVENT_BUS.addListener(HudBar::layerPre);
        NeoForge.EVENT_BUS.addListener(HudBar::layerPost);
        NeoForge.EVENT_BUS.addListener(HudInfo::receive);
        NeoForge.EVENT_BUS.addListener(HudInfo::key);
        NeoForge.EVENT_BUS.addListener(RaidHud::receive);
        NeoForge.EVENT_BUS.addListener(RaidHud::key);
        NeoForge.EVENT_BUS.addListener(RaidHud::layerPre);
        NeoForge.EVENT_BUS.addListener(AuctionScreen::receive);
        NeoForge.EVENT_BUS.addListener(AuctionScreen::clientTick);
        NeoForge.EVENT_BUS.addListener(PartyHud::receive);
        NeoForge.EVENT_BUS.addListener(VoiceFx::pre);
        NeoForge.EVENT_BUS.addListener(VoiceFx::post);
        NeoForge.EVENT_BUS.addListener(PartyHud::key);
        NeoForge.EVENT_BUS.addListener(QuestScreen::key);
        NeoForge.EVENT_BUS.addListener(QuestScreen::receive);
        NeoForge.EVENT_BUS.addListener(NickScreen::receive);   // 별빛 섬 닉네임 창
        NeoForge.EVENT_BUS.addListener(Nicks::receive);        // 닉네임 목록
        NeoForge.EVENT_BUS.addListener(BlessHud::receive);     // 통곡의 왕좌 가호 패널
        NeoForge.EVENT_BUS.addListener(Nicks::nameTag);        // 머리 위 이름표 = 닉네임
        NeoForge.EVENT_BUS.addListener(MountKey::key);
        NeoForge.EVENT_BUS.addListener(EscapeKey::key);
        NeoForge.EVENT_BUS.addListener(AccessoryLayer::receive);
        NeoForge.EVENT_BUS.addListener(AccessorySlots::receive);
        NeoForge.EVENT_BUS.addListener(AccessorySlots::render);
        NeoForge.EVENT_BUS.addListener(AccessorySlots::click);
        NeoForge.EVENT_BUS.addListener(AccessorySlots::release);
        NeoForge.EVENT_BUS.addListener(WarpScreen::receive);
        NeoForge.EVENT_BUS.addListener(CaptureInput::tick);
        NeoForge.EVENT_BUS.addListener(CombatBar::holdTick);
        NeoForge.EVENT_BUS.addListener(CaptureInput::receive);
        NeoForge.EVENT_BUS.addListener(BragChat::receive);
        NeoForge.EVENT_BUS.addListener(PlayerMenuScreen::receive);
        NeoForge.EVENT_BUS.addListener(ChatModeTag::receive);
        NeoForge.EVENT_BUS.addListener(ChatModeTag::render);
        NeoForge.EVENT_BUS.addListener(ArmoryScreen::receive);
        NeoForge.EVENT_BUS.addListener(SmeltScreen::receive);
        NeoForge.EVENT_BUS.addListener(TradeScreen::receive);
        NeoForge.EVENT_BUS.addListener(CasinoScreen::receive);
        NeoForge.EVENT_BUS.addListener(CaptureInput::fov);
        NeoForge.EVENT_BUS.addListener(this::openResearch);
        NeoForge.EVENT_BUS.addListener(GearTooltips::addDetails);
        NeoForge.EVENT_BUS.addListener(GearTooltips::color);
        NeoForge.EVENT_BUS.addListener(GearCard::pre);
    }

    private void openResearch(ScreenEvent.Opening event) {
        if (!(event.getNewScreen() instanceof ContainerScreen incoming)
            || incoming instanceof TitleScreen || incoming instanceof PetMarketScreen || incoming instanceof CharacterScreen || incoming instanceof UpgradeScreen || incoming instanceof UpgradeConfirmScreen || incoming instanceof ShopScreen            || incoming instanceof FoodStorageScreen || incoming instanceof AlchemyScreen || incoming instanceof CookingScreen || incoming instanceof InheritScreen || incoming instanceof ForgeScreen || incoming instanceof ResearchScreen || incoming instanceof CraftScreen || incoming instanceof PetStorageScreen || incoming instanceof WarpScreen || incoming instanceof RaidGateScreen || incoming instanceof SearchCampScreen) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        if (incoming.getMenu().getRowCount() == 3 && java.util.Set.of("펫 먹이통", "식량 저장소").contains(incoming.getTitle().getString())) {
            event.setNewScreen(new FoodStorageScreen(incoming.getMenu(), client.player.getInventory()));
            return;
        }
        if (incoming.getMenu().getRowCount() != 6) return;
        ResearchScreen previous = event.getCurrentScreen() instanceof ResearchScreen research ? research : null;
        if (PetMarketScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new PetMarketScreen(incoming.getMenu(),client.player.getInventory(),incoming.getTitle()));
        else if (SearchCampScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new SearchCampScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (TitleScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new TitleScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (CharacterScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new CharacterScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (UpgradeScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new UpgradeScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (RaidGateScreen.handles(incoming.getTitle().getString()))
            event.setNewScreen(new RaidGateScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (UpgradeConfirmScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new UpgradeConfirmScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (ShopScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new ShopScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle(),
                event.getCurrentScreen() instanceof ShopScreen shop ? shop : null));
        else if (AlchemyScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new AlchemyScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (WarpScreen.TITLE.equals(incoming.getTitle().getString()) || WarpScreen.VIEW_TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new WarpScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (CookingScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new CookingScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (InheritScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new InheritScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (ForgeScreen.MENU.equals(incoming.getTitle().getString()) || ForgeScreen.CRAFT.equals(incoming.getTitle().getString()))
            event.setNewScreen(new ForgeScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle()));
        else if (ResearchScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new ResearchScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle(), previous));
        else if (PetStorageScreen.TITLE.equals(incoming.getTitle().getString()))
            event.setNewScreen(new PetStorageScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle(),
                event.getCurrentScreen() instanceof PetStorageScreen box ? box : null));
        else if (CraftScreen.TITLE.equals(incoming.getTitle().getString()) || CraftScreen.isProductionTitle(incoming.getTitle().getString()))
            event.setNewScreen(new CraftScreen(incoming.getMenu(), client.player.getInventory(), incoming.getTitle(),
                event.getCurrentScreen() instanceof CraftScreen craft ? craft : null));
    }

    private void registerHud(RegisterGuiLayersEvent event) {
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath("pipitravel", "charge_circle"), (graphics, delta) -> ChargeOverlay.draw(graphics));
        event.registerBelow(VanillaGuiLayers.CROSSHAIR, ResourceLocation.fromNamespaceAndPath("pipitravel", "upgrade_fx"), (graphics, delta) -> UpgradeFx.drawHud(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "capture_aim"), (graphics, delta) -> CaptureInput.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "combat_bar"), (graphics, delta) -> HudBar.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "hud_info"), (graphics, delta) -> HudInfo.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "party_list"), (graphics, delta) -> PartyHud.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "bless_hud"), (graphics, delta) -> BlessHud.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "raid_hud"), (graphics, delta) -> RaidHud.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "ult_banner"), (graphics, delta) -> UltBanner.draw(graphics));
        event.registerAboveAll(ResourceLocation.fromNamespaceAndPath("pipitravel", "menu_bar"), (graphics, delta) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null && client.level != null && !client.options.hideGui
                && !(client.screen instanceof PipiMenu) && !(client.screen instanceof CasinoScreen) && !(client.screen instanceof StockScreen) && !(client.screen instanceof TitleScreen) && !CosmeticBridge.isScreen(client.screen) && !(client.screen instanceof ResearchScreen) && !(client.screen instanceof CraftScreen) && !(client.screen instanceof PetStorageScreen) && !(client.screen instanceof ForgeScreen) && !(client.screen instanceof AlchemyScreen) && !(client.screen instanceof CookingScreen) && !(client.screen instanceof InheritScreen) && !(client.screen instanceof ShopScreen) && !(client.screen instanceof UpgradeScreen) && !(client.screen instanceof UpgradeConfirmScreen) && !(client.screen instanceof RaidGateScreen) &&!(client.screen instanceof CharacterScreen) && !(client.screen instanceof PetMarketScreen) && !(client.screen instanceof ArmoryScreen) && !(client.screen instanceof SmeltScreen) && !(client.screen instanceof TradeScreen) && !(client.screen instanceof SearchCampScreen)) drawBar(graphics, false);
        });
    }

    /** Full-screen custom screens that must not show the bottom HUD bar. */
    static boolean customScreen(Object screen) {
        return screen instanceof PipiMenu || screen instanceof CasinoScreen || screen instanceof StockScreen || screen instanceof TitleScreen || CosmeticBridge.isScreen(screen) || screen instanceof ResearchScreen || screen instanceof CraftScreen || screen instanceof PetStorageScreen
            || screen instanceof ForgeScreen || screen instanceof AlchemyScreen || screen instanceof CookingScreen || screen instanceof InheritScreen
            || screen instanceof ShopScreen || screen instanceof UpgradeScreen || screen instanceof CharacterScreen || screen instanceof PetMarketScreen
            || screen instanceof FoodStorageScreen || screen instanceof WarpScreen || screen instanceof UpgradeConfirmScreen || screen instanceof ArmoryScreen || screen instanceof SmeltScreen || screen instanceof TradeScreen || screen instanceof AuctionScreen || screen instanceof RaidGateScreen || screen instanceof SearchCampScreen;
    }

    static void drawBar(GuiGraphics graphics, boolean expanded) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;
        int right = expanded ? 333 : 149;
        int bottom = expanded ? 36 : 52;
        graphics.fill(8, 8, right, bottom, 0xDE171D2C);
        graphics.fill(8, 35, right, 36, 0xFF7686B1);
        if (!expanded) HudInfo.drawGold(graphics, 17, 39);
        graphics.drawString(client.font, "삐삐서버", 17, 18, 0xFFF1F3FF);
        int minutes = (int) ((Math.floorMod(client.level.getDayTime(), 24000L) * 60 / 1000 + 360) % 1440);
        graphics.drawString(client.font, "%02d:%02d".formatted(minutes / 60, minutes % 60), 72, 18, 0xFFCDD5ED);
        graphics.drawString(client.font, "F1", 123, 18, 0xFFE8C579);
    }
}

