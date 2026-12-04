package com.hibiscusmc.hmccosmetics.hooks.misc;

import com.hibiscusmc.hmccosmetics.util.MessagesUtil;
import me.lojosho.hibiscuscommons.hooks.Hook;
import org.bukkit.entity.Player;
import org.geysermc.floodgate.api.FloodgateApi;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Tells apart the players who are on Bedrock Edition and therefore see this server through Geyser.
 * <p>
 * Floodgate is what answers, rather than Geyser itself, because Geyser usually runs on the proxy
 * where its API cannot be reached from a backend server, while Floodgate is installed here.
 * </p>
 * The wardrobe is the one feature that has to care: everything it shows a player is built out of
 * packets whose Java meaning does not survive the trip through Geyser. See
 * {@link com.hibiscusmc.hmccosmetics.user.manager.UserWardrobeManager}.
 */
public class HookFloodgate extends Hook {

    private static HookFloodgate instance;

    public HookFloodgate() {
        super("floodgate");
        instance = this;
    }

    /**
     * Whether this player joined from Bedrock Edition. Always false while Floodgate is not installed,
     * which is also the right answer then: without Floodgate no Bedrock player can be connected.
     */
    public static boolean isBedrockPlayer(@Nullable Player player) {
        // isDetected, not isActive: the Hook base only ever sets "detected", and "active" is left to
        // each concrete hook to set inside its own load(). This one has nothing to load, so active
        // would stay false forever and silently turn the whole hook into a no-op.
        if (player == null || instance == null || !instance.isDetected()) return false;

        try {
            return FloodgateApi.getInstance().isFloodgatePlayer(player.getUniqueId());
        } catch (Throwable t) {
            MessagesUtil.sendDebugMessages("Floodgate is present but could not be asked about "
                    + player.getName() + ": " + t);
            return false;
        }
    }

    /**
     * Whether this player gets the wardrobe's own Bedrock forms: a Bedrock player, unless the survival
     * core has the proxy's EnhancedBedrock draw the Java dialog for them. An older core says so with its
     * {@code java-dialogs} flag ({@code ClientFeature.JAVA_DIALOGS}); a newer one dropped native forms and
     * that feature with them, so the dialog is always drawn. The core is asked by reflection, since this
     * plugin does not build against it; without it the forms stay.
     */
    public static boolean getsBedrockForms(@Nullable Player player) {
        return isBedrockPlayer(player) && !coreJavaDialogs(player);
    }

    private static boolean coreJavaDialogs(@NotNull Player player) {
        try {
            Class<?> api = Class.forName("gg.dropmc.survival.core.feature.bedrock.api.BedrockAPI");
            @SuppressWarnings({"unchecked", "rawtypes"})
            Class<? extends Enum> feature = (Class<? extends Enum>)
                    Class.forName("gg.dropmc.survival.core.feature.bedrock.api.ClientFeature");
            Object javaDialogs = null;
            for (Object constant : feature.getEnumConstants()) {
                if (((Enum<?>) constant).name().equals("JAVA_DIALOGS")) javaDialogs = constant;
            }
            if (javaDialogs == null) return true;
            return (boolean) api.getMethod("supports", Player.class, feature).invoke(null, player, javaDialogs);
        } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError e) {
            return false;
        }
    }
}
