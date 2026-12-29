package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.logging.Logger;
import org.bukkit.util.CachedServerIcon;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class OwnIconTest {

    private static final CachedServerIcon IMAGE = () -> "data";

    @TempDir
    private Path folder;
    private int loaded;

    @Test
    void readsTheFileOnlyWhenItIsNew() throws Exception {
        Path file = folder.resolve(OwnIcon.FILE_NAME);
        OwnIcon icon = new OwnIcon(file, image -> {
            loaded++;
            if (Files.size(image.toPath()) > 5) {
                throw new IllegalArgumentException("Must be 64 pixels wide");
            }
            return IMAGE;
        }, new Now(), Logger.getAnonymousLogger());

        icon.refresh();
        assertEquals(Optional.empty(), icon.current());

        Files.writeString(file, "image");
        icon.refresh();
        icon.refresh();
        assertEquals(Optional.of(IMAGE), icon.current());
        assertEquals(1, loaded);

        Files.writeString(file, "too large");
        icon.refresh();
        icon.refresh();
        assertEquals(Optional.empty(), icon.current());
        assertEquals(2, loaded, "one warning per file");

        Files.delete(file);
        icon.refresh();
        assertEquals(Optional.empty(), icon.current());
    }
}
