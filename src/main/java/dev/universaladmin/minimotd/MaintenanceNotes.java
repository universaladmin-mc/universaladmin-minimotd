package dev.universaladmin.minimotd;

import dev.universaladmin.scheduler.TaskScheduler;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Keeps the {@link MaintenanceInfo} for as long as the maintenance lasts, in
 * a small file, because there is hardly any maintenance without a restart.
 * Reading it is safe on any thread.
 */
final class MaintenanceNotes {

    /**
     * After a start UniversalAdmin still has to load whether maintenance is
     * on. Until then "it is off" is no reason to forget anything.
     */
    static final Duration PATIENCE = Duration.ofSeconds(60);

    /** Whose maintenance it is; {@link #UNKNOWN} if it only shows that there is one, after a restart for example. */
    enum Scope { SERVER, NETWORK, UNKNOWN }

    private static final String REASON = "maintenance.reason";
    private static final String END = "maintenance.end";

    private final Path file;
    private final TaskScheduler scheduler;
    private final Logger logger;
    private final Instant started;

    private volatile MaintenanceInfo current = MaintenanceInfo.NONE;
    /** What is in maintenance, as far as it is known. */
    private final Set<Scope> on = EnumSet.noneOf(Scope.class);

    MaintenanceNotes(Path file, TaskScheduler scheduler, Logger logger, Instant started) {
        this.file = file;
        this.scheduler = scheduler;
        this.logger = logger;
        this.started = started;
    }

    MaintenanceInfo current() {
        return current;
    }

    /** Reads the file. Once, when the extension starts. */
    void load() {
        try {
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.loadFromString(Files.readString(file));
            String end = yaml.getString(END);
            current = new MaintenanceInfo(yaml.getString(REASON), end == null ? null : Instant.parse(end));
        } catch (NoSuchFileException nothingKept) {
            // No maintenance the last time.
        } catch (IOException | InvalidConfigurationException | DateTimeException e) {
            logger.log(Level.WARNING, "Could not read " + file + " - the reason and the end of the maintenance are unknown.", e);
        }
    }

    synchronized void change(UnaryOperator<MaintenanceInfo> change) {
        MaintenanceInfo changed = change.apply(current);
        if (!changed.equals(current)) {
            current = changed;
            scheduler.runAsync(this::save);
        }
    }

    /**
     * Somebody has switched maintenance on. What was said about the last one
     * does not hold for this one - unless there is maintenance already, and
     * this only adds to it.
     *
     * @param reason {@code null} if none was given
     */
    synchronized void begun(Scope scope, String reason) {
        boolean already = !on.isEmpty();
        on.add(scope);
        change(info -> {
            MaintenanceInfo known = already ? info : MaintenanceInfo.NONE;
            return reason == null ? known : known.withReason(reason);
        });
    }

    /**
     * Somebody has switched maintenance off.
     *
     * @param still there is maintenance even so: the other scope's, or it has been switched on again
     */
    synchronized void ended(Scope scope, boolean still) {
        // What it was before is most likely this one. If not, it shows within a second.
        on.removeAll(EnumSet.of(scope, Scope.UNKNOWN));
        if (!still) {
            on.clear();
            change(over -> MaintenanceInfo.NONE);
        }
    }

    /** Called again and again: not everything that ends or begins somewhere in a network is told here. */
    synchronized void watch(BooleanSupplier maintenance, Instant now) {
        if (maintenance.getAsBoolean()) {
            if (on.isEmpty()) {
                on.add(Scope.UNKNOWN);
            }
        } else if (!on.isEmpty() || started.plus(PATIENCE).isBefore(now)) {
            on.clear();
            change(over -> MaintenanceInfo.NONE);
        }
    }

    /** Writes what is current now - whichever of several saves comes last, it has the newest. */
    private synchronized void save() {
        MaintenanceInfo info = current;
        try {
            if (info.equals(MaintenanceInfo.NONE)) {
                Files.deleteIfExists(file);
                return;
            }
            YamlConfiguration yaml = new YamlConfiguration();
            yaml.set(REASON, info.reason());
            yaml.set(END, info.end() == null ? null : info.end().toString());
            Files.createDirectories(file.getParent());
            Path written = file.resolveSibling(file.getFileName() + ".new");
            Files.writeString(written, yaml.saveToString());
            Files.move(written, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            logger.log(Level.WARNING, "Could not write " + file + " - after a restart the reason and the end of the maintenance "
                    + "are unknown.", e);
        }
    }
}
