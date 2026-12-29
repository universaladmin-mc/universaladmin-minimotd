package dev.universaladmin.minimotd;

import dev.universaladmin.core.UniversalAdmin;
import dev.universaladmin.core.UniversalAdminProvider;
import dev.universaladmin.localization.MessageBundles;
import java.util.Optional;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * UniversalAdmin MiniMOTD: connects MiniMOTD (by jmp) to UniversalAdmin -
 * the server list shows maintenance, and neither its player count nor its
 * list of names gives vanished staff away. Needs UniversalAdmin 2.0 or newer.
 * MiniMOTD itself is not required: without it the same goes for the server's
 * own text.
 */
public final class MiniMotdPlugin extends JavaPlugin {

    private static final String REQUIRED_API = "2.0";

    @Override
    public void onEnable() {
        Optional<UniversalAdmin> universalAdmin = UniversalAdminProvider.find();
        if (universalAdmin.isEmpty()) {
            stop("UniversalAdmin is not running - UniversalAdminMiniMOTD needs it and disables itself.");
            return;
        }
        if (!ApiVersion.atLeast(REQUIRED_API)) {
            stop("UniversalAdminMiniMOTD needs UniversalAdmin 2.0 or newer - please update it (/admin update), then restart the server.");
            return;
        }
        MessageBundles.register(this, universalAdmin.get().messages(), "en_US", "de_DE");
        universalAdmin.get().extensions().register(this, new MiniMotdModule(this, universalAdmin.get()));
        universalAdmin.get().extensions().updatesFrom(this, "universaladmin-mc/universaladmin-minimotd", "universaladmin-minimotd-");
    }

    private void stop(String reason) {
        getLogger().severe(reason);
        getServer().getPluginManager().disablePlugin(this);
    }
}
