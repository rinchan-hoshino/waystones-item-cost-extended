package dev.rinchan.waystonesitemcost.mixin.client;

import dev.rinchan.waystonesitemcost.MixinGuard;
import dev.rinchan.waystonesitemcost.client.LegacyWaystoneButtonLayout;
import dev.rinchan.waystonesitemcost.config.PaymentConfig;
import dev.rinchan.waystonesitemcost.minecraft.PaymentTooltipHelper;
import dev.rinchan.waystonesitemcost.payment.LegacyTeleportHandler;
import dev.rinchan.waystonesitemcost.payment.PaymentStatus;
import java.util.ArrayList;
import net.blay09.mods.waystones.api.IWaystone;
import net.blay09.mods.waystones.client.gui.widget.WaystoneButton;
import net.blay09.mods.waystones.core.WarpMode;
import net.blay09.mods.waystones.menu.WaystoneSelectionMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WaystoneButton.class)
public abstract class LegacyWaystoneButtonMixin {
    @Shadow @Final private IWaystone waystone;
    @Shadow @Final private int xpLevelCost;

    @Inject(method = "renderWidget", at = @At("TAIL"))
    private void itemCostExtended$renderCustomCost(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
        try {
            if (!PaymentConfig.legacyEnableCustomItemCosts()) return;
            Minecraft mc = Minecraft.getInstance();
            var player = mc.player;
            if (player == null || waystone == null) return;
            WarpMode warpMode = null;
            IWaystone fromWaystone = null;
            if (mc.screen instanceof AbstractContainerScreen<?> containerScreen
                && containerScreen.getMenu() instanceof WaystoneSelectionMenu menu) {
                warpMode = menu.getWarpMode();
                fromWaystone = menu.getWaystoneFrom();
            } else if (player.containerMenu instanceof WaystoneSelectionMenu menu) {
                warpMode = menu.getWarpMode();
                fromWaystone = menu.getWaystoneFrom();
            }
            var costs = LegacyTeleportHandler.resolveCosts(player, waystone, warpMode, fromWaystone);
            if (costs.isEmpty()) return;

            var self = (WaystoneButton) (Object) this;
            var preview = LegacyTeleportHandler.preview(player, costs);
            boolean canPay = preview.status() == PaymentStatus.SUCCESS;

            var first = costs.get(0);
            String label = String.valueOf(first.count());
            var layout = LegacyWaystoneButtonLayout.compute(
                self.getX(),
                self.getY(),
                self.getWidth(),
                self.getHeight(),
                this.xpLevelCost,
                mc.font.width("+"),
                mc.font.width(label),
                mc.font.width(self.getMessage())
            );

            graphics.renderFakeItem(first.item(), layout.iconX(), layout.iconY());
            int color = canPay ? 0x55FF55 : 0xFF5555;
            if (layout.countOverlaid()) {
                graphics.pose().pushPose();
                graphics.pose().translate(0.0F, 0.0F, 200.0F);
                graphics.drawString(mc.font, label, layout.countX(), layout.countY(), color, true);
                graphics.pose().popPose();
            } else {
                graphics.drawString(mc.font, label, layout.countX(), layout.countY(), color, true);
            }

            if (self.isHoveredOrFocused()
                && PaymentConfig.showPaymentPreviewTooltip()
                && layout.shouldRenderItemTooltip(mouseX)) {
                var tooltip = new ArrayList<Component>();
                for (var cost : costs) {
                    tooltip.add(Component.translatable(
                        "tooltip.waystones_item_cost_extended.legacy_item_cost",
                        cost.count(),
                        cost.item().getHoverName()
                    ).withStyle(canPay ? ChatFormatting.GREEN : ChatFormatting.RED));
                }
                PaymentTooltipHelper.appendPreviewLines(preview, tooltip);
                graphics.renderComponentTooltip(mc.font, tooltip, mouseX, mouseY);
            }
        } catch (Throwable t) {
            MixinGuard.logOnce("WaystoneButton.renderWidget", t);
        }
    }
}
