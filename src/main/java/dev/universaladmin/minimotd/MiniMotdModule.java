package dev.universaladmin.minimotd;

import dev.universaladmin.audit.AuditEvent;
import dev.universaladmin.audit.AuditEventType;
import dev.universaladmin.core.UniversalAdmin;
import dev.universaladmin.gui.GuiGlass;
import dev.universaladmin.minimotd.MaintenanceNotes.Scope;
import dev.universaladmin.module.GuiIcon;
import dev.universaladmin.module.MenuGroup;
import dev.universaladmin.module.Module;
import dev.universaladmin.module.ModuleContext;
import dev.universaladmin.module.ModuleDescriptor;
import dev.universaladmin.module.ModuleId;
import dev.universaladmin.permission.PermissionDefault;
import dev.universaladmin.permission.PermissionDefinition;
import dev.universaladmin.permission.PermissionNode;
import dev.universaladmin.status.MaintenanceStatus;
import dev.universaladmin.status.PlayerStatus;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Predicate;
import org.bukkit.Server;
import org.bukkit.plugin.Plugin;

/**
 * The module "MiniMOTD": watches over what this server answers to a server
 * list (see {@link ServerListListener}), and lets staff look at it and change
 * it under {@code /admin}.
 */
final class MiniMotdModule implements Module {

    static final ModuleId ID = ModuleId.of("minimotd", "minimotd");

    private static final long ONE_SECOND = 20L;

    /** Maintenance is switched on and off with these - by hand, from the menu or by the schedule. */
    private static final Map<AuditEventType, Scope> MAINTENANCE_STARTS = Map.of(
            AuditEventType.core("server.maintenance.enable"), Scope.SERVER,
            AuditEventType.core("server.maintenance.network.enable"), Scope.NETWORK);
    private static final Map<AuditEventType, Scope> MAINTENANCE_ENDS = Map.of(
            AuditEventType.core("server.maintenance.disable"), Scope.SERVER,
            AuditEventType.core("server.maintenance.network.disable"), Scope.NETWORK);

    private static final ModuleDescriptor DESCRIPTOR = ModuleDescriptor.builder(ID, "MiniMOTD")
            .description("MiniMOTD: maintenance in the server list, vanished players not.")
            .icon(new GuiIcon("name_tag", "MiniMOTD"))
            .menu(ServerListPage.ID, MiniMotdActions.VIEW_PERMISSION)
            .menuGroup(MenuGroup.SERVER)
            .menuOrder(32)
            .color(GuiGlass.CYAN)
            .build();

    private final Plugin plugin;
    private final UniversalAdmin platform;

    MiniMotdModule(Plugin plugin, UniversalAdmin platform) {
        this.plugin = plugin;
        this.platform = platform;
    }

    @Override
    public ModuleDescriptor descriptor() {
        return DESCRIPTOR;
    }

    @Override
    public void onEnable(ModuleContext context) {
        Server server = plugin.getServer();
        Clock clock = Clock.systemDefaultZone();
        Path folder = plugin.getDataFolder().toPath();
        BooleanSupplier maintenance =
                () -> platform.services().get(MaintenanceStatus.class).map(MaintenanceStatus::active).orElse(false);
        Predicate<UUID> vanished =
                player -> platform.services().get(PlayerStatus.class).map(status -> status.vanished(player)).orElse(false);
        IntSupplier vanishedOnline =
                () -> platform.services().get(PlayerStatus.class).map(PlayerStatus::vanishedOnline).orElse(0);

        MiniMotdSettings.definitions(platform.messages()).forEach(context::registerSetting);

        TimeWords words = new TimeWords(platform.messages(), clock.getZone());
        MaintenanceText text = new MaintenanceText(platform.messages(), clock.getZone());
        MaintenanceNotes notes = new MaintenanceNotes(
                folder.resolve("maintenance.yml"), platform.scheduler(), context.logger(), clock.instant());
        notes.load();
        OwnIcon icon = new OwnIcon(
                folder.resolve(OwnIcon.FILE_NAME), server::loadServerIcon, platform.scheduler(), context.logger());
        icon.refresh();
        MiniMotd miniMotd = new MiniMotd(server);
        OwnEntry entry = new OwnEntry(
                () -> ServerListPing.ask(ownAddress(server), protocol(server)),
                () -> PaperFile.onlyForProxies(Path.of("config", "paper-global.yml")), platform.scheduler(), Instant::now);
        ServerList list = new ServerList(platform.settings(), maintenance, vanishedOnline, notes, text, words, entry, icon,
                miniMotd, server.getServerConfig().isProxyEnabled());

        permission(context, MiniMotdActions.VIEW_PERMISSION, "See the server list page");
        permission(context, MiniMotdActions.MAINTENANCE_PERMISSION, "Switch the maintenance text in the server list on and off");
        permission(context, MiniMotdActions.TEXTS_PERMISSION, "Change the maintenance text in the server list");
        permission(context, MiniMotdActions.END_PERMISSION, "Say when the maintenance should be over");
        permission(context, MiniMotdActions.RELOAD_PERMISSION, "Reload MiniMOTD");

        context.registerAction(MiniMotdActions.showMaintenance(platform));
        context.registerAction(MiniMotdActions.setTexts(platform));
        context.registerAction(MiniMotdActions.setEnd(notes, maintenance, words, clock));
        context.registerAction(MiniMotdActions.reload(platform, miniMotd));

        ServerListPage page = new ServerListPage(platform, list);
        context.registerPage(page);
        context.registerCommand(new MiniMotdCommand(page, list));

        context.subscribeAudit(event -> follow(notes, maintenance, event));
        boolean looksAfterTheServerListItself = ApiVersion.atLeast("2.5");
        Predicate<UUID> hidden = vanished;
        if (!looksAfterTheServerListItself) {
            VanishedPlayers players = new VanishedPlayers(server, vanished, System::nanoTime);
            context.registerListener(players);
            hidden = players::hidden;
        }
        context.registerListener(new ServerListListener(
                platform.settings(), hidden, maintenance, text, notes, icon, looksAfterTheServerListItself));
        // For the network it may also be switched on another server: nothing tells about that here.
        context.resources().task(server.getScheduler().runTaskTimer(platform.plugin(), () -> {
            notes.watch(maintenance, clock.instant());
            if (maintenance.getAsBoolean()) {
                icon.refresh();
            }
        }, ONE_SECOND, ONE_SECOND));
    }

    private static void permission(ModuleContext context, PermissionNode node, String description) {
        context.registerPermission(new PermissionDefinition(node, description, PermissionDefault.OP));
    }

    /**
     * Without a reason UniversalAdmin keeps the one of the last maintenance.
     * That one is gone here: visitors would take it for today's.
     */
    static void follow(MaintenanceNotes notes, BooleanSupplier maintenance, AuditEvent event) {
        if (!event.success()) {
            return;
        }
        if (MAINTENANCE_STARTS.containsKey(event.type())) {
            notes.begun(MAINTENANCE_STARTS.get(event.type()), event.reason());
        } else if (MAINTENANCE_ENDS.containsKey(event.type())) {
            notes.ended(MAINTENANCE_ENDS.get(event.type()), maintenance.getAsBoolean());
        }
    }

    /** Where this server can be reached from itself. */
    private static InetSocketAddress ownAddress(Server server) {
        InetSocketAddress bound = server.getIp().isBlank() ? null : new InetSocketAddress(server.getIp(), server.getPort());
        boolean anywhere = bound == null || bound.isUnresolved() || bound.getAddress().isAnyLocalAddress();
        return anywhere ? new InetSocketAddress(InetAddress.getLoopbackAddress(), server.getPort()) : bound;
    }

    @SuppressWarnings("deprecation") // The only place the number can be had from.
    private static int protocol(Server server) {
        return server.getUnsafe().getProtocolVersion();
    }
}
