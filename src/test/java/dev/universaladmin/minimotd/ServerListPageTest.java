package dev.universaladmin.minimotd;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.universaladmin.core.UniversalAdmin;
import java.lang.reflect.Proxy;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

class ServerListPageTest {

    /** UniversalAdmin 2.5 and newer asks this again at every click and update of a page that is open. */
    @Test
    void isForThoseWhoMaySeeIt() {
        UniversalAdmin platform = (UniversalAdmin) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {UniversalAdmin.class},
                (proxy, method, args) -> null);
        ServerListPage page = new ServerListPage(platform, null);

        assertTrue(page.mayOpen(viewer("universaladmin.minimotd.view")));
        assertFalse(page.mayOpen(viewer("universaladmin.minimotd.texts")));
    }

    private static Player viewer(String permission) {
        return (Player) Proxy.newProxyInstance(ServerListPageTest.class.getClassLoader(), new Class<?>[] {Player.class},
                (proxy, method, args) -> method.getName().equals("hasPermission") && permission.equals(args[0]));
    }
}
