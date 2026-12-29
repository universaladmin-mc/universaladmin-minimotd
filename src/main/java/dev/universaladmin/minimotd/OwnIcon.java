package dev.universaladmin.minimotd;

import dev.universaladmin.scheduler.TaskScheduler;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileTime;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.util.CachedServerIcon;

/**
 * The server's icon during maintenance, if the owner has put one into the
 * extension's folder. Without one the usual icon stays.
 */
final class OwnIcon {

    static final String FILE_NAME = "maintenance.png";

    /** Reads an image; throws if it is not one of 64 x 64 pixels. */
    interface Loader {
        CachedServerIcon load(File file) throws Exception;
    }

    private record Version(FileTime changed, long size) {
    }

    private final Path file;
    private final Loader loader;
    private final TaskScheduler scheduler;
    private final Logger logger;

    private volatile CachedServerIcon icon;
    /** What was read last, also if that failed: one warning per file is enough. */
    private Version read;

    OwnIcon(Path file, Loader loader, TaskScheduler scheduler, Logger logger) {
        this.file = file;
        this.loader = loader;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    Optional<CachedServerIcon> current() {
        return Optional.ofNullable(icon);
    }

    /** Looks whether there is a new file. Returns at once; reads it off the main thread. */
    void refresh() {
        scheduler.runAsync(this::readIfNew);
    }

    private synchronized void readIfNew() {
        try {
            BasicFileAttributes attributes = Files.readAttributes(file, BasicFileAttributes.class);
            Version version = new Version(attributes.lastModifiedTime(), attributes.size());
            if (version.equals(read)) {
                return;
            }
            read = version;
            icon = loader.load(file.toFile());
        } catch (NoSuchFileException none) {
            read = null;
            icon = null;
        } catch (Exception e) {
            icon = null;
            logger.warning(file + " cannot be used as the server's icon, so the usual one stays - it has to be a PNG image of "
                    + "64 x 64 pixels. (" + e.getMessage() + ")");
        }
    }
}
