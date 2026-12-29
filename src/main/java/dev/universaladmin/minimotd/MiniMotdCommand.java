package dev.universaladmin.minimotd;

import dev.universaladmin.command.Arguments;
import dev.universaladmin.command.BaseAdminCommand;
import dev.universaladmin.command.CommandInvocation;
import dev.universaladmin.localization.MessageKey;
import dev.universaladmin.permission.PermissionNode;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

/**
 * {@code /admin minimotd}: opens the page, or on the console shows the same
 * in words. No shortcut of its own - {@code /minimotd} is MiniMOTD's.
 */
final class MiniMotdCommand extends BaseAdminCommand {

    private static final List<String> SWITCH = List.of("on", "off");
    private static final List<String> END_EXAMPLES = List.of("30m", "2h", "18:30", EndTime.UNKNOWN);

    private final ServerListPage page;
    private final ServerList list;

    MiniMotdCommand(ServerListPage page, ServerList list) {
        super("minimotd", MiniMotdActions.VIEW_PERMISSION, MessageKey.of("minimotd.command.usage"),
                MessageKey.of("minimotd.command.description"));
        this.page = page;
        this.list = list;
    }

    @Override
    public void execute(CommandInvocation invocation) {
        Optional<Player> player = invocation.player();
        if (invocation.argCount() == 0 && player.isPresent()) {
            page.open(player.get());
            return;
        }
        String what = invocation.arg(0).orElse("status").toLowerCase(Locale.ROOT);
        Optional<Boolean> on = invocation.arg(1).map(text -> text.toLowerCase(Locale.ROOT))
                .filter(SWITCH::contains).map("on"::equals);
        if (what.equals("status")) {
            status(invocation);
        } else if (what.equals("maintenance") && on.isPresent()) {
            invocation.run(MiniMotdActions.SHOW_MAINTENANCE, on.get());
        } else if (what.equals("vanished") && on.isPresent()) {
            invocation.run(MiniMotdActions.HIDE_VANISHED, on.get());
        } else if (what.equals("end") && invocation.argCount() > 1) {
            invocation.run(MiniMotdActions.SET_END, invocation.joinArgs(1));
        } else if (what.equals("reload")) {
            invocation.run(MiniMotdActions.RELOAD, null);
        } else {
            invocation.usage(this);
        }
    }

    private void status(CommandInvocation invocation) {
        boolean maintenance = list.maintenance().getAsBoolean();
        invocation.reply(maintenance ? "minimotd.gui.during.on" : "minimotd.gui.during.off");
        invocation.line(list.settings().get(MiniMotdSettings.MAINTENANCE)
                ? "minimotd.gui.maintenance.on" : "minimotd.gui.maintenance.off");
        list.maintenanceLines().ifPresent(lines -> TextLines.of(lines)
                .forEach(line -> invocation.send(Component.text("  ").append(line))));
        if (maintenance) {
            end(invocation);
        }
        invocation.line(list.settings().get(MiniMotdSettings.HIDE_VANISHED)
                ? "minimotd.gui.vanished.on" : "minimotd.gui.vanished.off");
        list.miniMotd().version().ifPresentOrElse(
                version -> invocation.line("minimotd.gui.minimotd.running", version),
                () -> invocation.line("minimotd.gui.minimotd.missing"));
        if (list.behindProxy()) {
            invocation.line("minimotd.gui.now.proxy-1");
            invocation.line("minimotd.gui.now.proxy-2");
        }
    }

    private void end(CommandInvocation invocation) {
        Instant now = Instant.now();
        TimeWords words = new TimeWords(invocation.messages(), list.words().zone());
        list.notes().current().endAfter(now).ifPresentOrElse(
                at -> invocation.line("minimotd.gui.end.known", words.moment(at, now), words.remaining(Duration.between(now, at))),
                () -> invocation.line("minimotd.gui.end.unknown"));
    }

    @Override
    public List<String> complete(CommandInvocation invocation) {
        if (invocation.argCount() <= 1) {
            Map<String, PermissionNode> arguments = new LinkedHashMap<>();
            arguments.put("status", MiniMotdActions.VIEW_PERMISSION);
            arguments.put("maintenance", MiniMotdActions.MAINTENANCE_PERMISSION);
            arguments.put("end", MiniMotdActions.END_PERMISSION);
            arguments.put("vanished", MiniMotdActions.VANISHED_PERMISSION);
            arguments.put("reload", MiniMotdActions.RELOAD_PERMISSION);
            arguments.values().removeIf(permission -> !invocation.hasPermission(permission));
            return Arguments.matching(arguments.keySet(), invocation.currentArg());
        }
        if (invocation.argCount() > 2) {
            return List.of();
        }
        return switch (invocation.arg(0).orElse("").toLowerCase(Locale.ROOT)) {
            case "maintenance", "vanished" -> Arguments.matching(SWITCH, invocation.currentArg());
            case "end" -> Arguments.matching(END_EXAMPLES, invocation.currentArg());
            default -> List.of();
        };
    }
}
