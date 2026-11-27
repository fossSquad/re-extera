package ni.shikatu.re_extera.utils;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import ni.shikatu.re_extera.Main;
import org.telegram.ui.ActionBar.BaseFragment;

/**
 * Compatibility layer for exteraGram main-menu configuration.
 *
 * exteraGram 13.2.2 moved the layout from {@code ExteraConfig} to the Kotlin
 * {@code com.exteragram.messenger.drawer.MainMenuLayout} holder. Older clients
 * still expose the layout through {@code ExteraConfig}, so both locations are
 * resolved reflectively.
 */
public final class ExteraMenuCompat {
    public static final int DIVIDER_ID = -1;
    public static final int SETTINGS_ID = 8;
    public static final int PLUGINS_ID = 102;
    public static final int BOTS_ID = 105;

    private static Class<?> layoutHolder;
    private static Method getLayoutMethod;
    private static Method getHiddenMethod;
    private static Method getDefaultLayoutMethod;
    private static Method saveLayoutMethod;
    private static Method ensureSettingsVisibilityMethod;

    private static Class<?> menuItemClass;
    private static Method menuItemGetById;

    private static Class<?> menuHelperClass;
    private static Class<?> menuContextClass;
    private static Method createMenuContextMethod;
    private static Method resolveDrawerMenuItemsMethod;

    private ExteraMenuCompat() {
    }

    private static void resolveLayoutHolder() {
        if (layoutHolder != null) {
            return;
        }
        String[] candidates = {
                "com.exteragram.messenger.drawer.MainMenuLayout",
                "com.exteragram.messenger.ExteraConfig"
        };
        for (String name : candidates) {
            try {
                Class<?> clazz = Class.forName(name);
                layoutHolder = null;
                getLayoutMethod = null;
                getHiddenMethod = null;
                getDefaultLayoutMethod = null;
                saveLayoutMethod = null;
                ensureSettingsVisibilityMethod = null;
                getLayoutMethod = clazz.getMethod("getMainMenuLayout");
                getHiddenMethod = clazz.getMethod("getMainMenuHiddenItems");
                getDefaultLayoutMethod = clazz.getMethod("getDefaultMainMenuLayout");
                try {
                    saveLayoutMethod = clazz.getMethod("saveMainMenuLayout");
                } catch (NoSuchMethodException ignored) {
                }
                layoutHolder = clazz;
                for (Method method : clazz.getDeclaredMethods()) {
                    if ("ensureSettingsVisibility".equals(method.getName()) && method.getParameterCount() == 0) {
                        method.setAccessible(true);
                        ensureSettingsVisibilityMethod = method;
                        break;
                    }
                }
                return;
            } catch (Throwable ignored) {
            }
        }
        Main.log("ExteraMenuCompat: main menu layout holder not found", new Object[0]);
    }

    public static List<Integer> getLayout() {
        resolveLayoutHolder();
        if (getLayoutMethod == null) {
            return new ArrayList<>();
        }
        try {
            Object value = getLayoutMethod.invoke(null);
            if (value instanceof List) {
                return (List<Integer>) value;
            }
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.getLayout: %s", e.getMessage());
        }
        return new ArrayList<>();
    }

    public static List<Integer> getHidden() {
        resolveLayoutHolder();
        if (getHiddenMethod == null) {
            return new ArrayList<>();
        }
        try {
            Object value = getHiddenMethod.invoke(null);
            if (value instanceof List) {
                return (List<Integer>) value;
            }
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.getHidden: %s", e.getMessage());
        }
        return new ArrayList<>();
    }

    public static List<Integer> getDefaultLayout() {
        resolveLayoutHolder();
        if (getDefaultLayoutMethod == null) {
            return new ArrayList<>();
        }
        try {
            Object value = getDefaultLayoutMethod.invoke(null);
            if (value instanceof List) {
                return (List<Integer>) value;
            }
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.getDefaultLayout: %s", e.getMessage());
        }
        return new ArrayList<>();
    }

    public static void saveLayout() {
        resolveLayoutHolder();
        if (saveLayoutMethod == null) {
            return;
        }
        try {
            saveLayoutMethod.invoke(null);
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.saveLayout: %s", e.getMessage());
        }
    }

    public static void ensureSettingsVisibility() {
        resolveLayoutHolder();
        if (ensureSettingsVisibilityMethod == null) {
            return;
        }
        try {
            ensureSettingsVisibilityMethod.invoke(null);
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.ensureSettingsVisibility: %s", e.getMessage());
        }
    }

    public static boolean isKnownMenuItem(int id) {
        if (id == DIVIDER_ID) {
            return true;
        }
        try {
            if (menuItemClass == null) {
                try {
                    menuItemClass = Class.forName("com.exteragram.messenger.drawer.MainMenuItem");
                } catch (ClassNotFoundException ignored) {
                    menuItemClass = Class.forName("com.exteragram.messenger.MainMenuItem");
                }
                menuItemGetById = menuItemClass.getMethod("getById", Integer.TYPE);
            }
            return menuItemGetById.invoke(null, Integer.valueOf(id)) != null;
        } catch (Throwable e) {
            return id == SETTINGS_ID || id == PLUGINS_ID || id == BOTS_ID;
        }
    }

    private static void resolveMenuHelper() {
        if (menuHelperClass != null) {
            return;
        }
        String[] candidates = {
                "com.exteragram.messenger.drawer.MainMenuHelper",
                "com.exteragram.messenger.utils.chats.MainMenuHelper"
        };
        for (String name : candidates) {
            try {
                Class<?> clazz = Class.forName(name);
                Class<?> context = Class.forName(name + "$MenuContext");
                Method create = clazz.getMethod("createMenuContext", Integer.TYPE, BaseFragment.class);
                Method resolve = clazz.getMethod("resolveDrawerMenuItems", Integer.TYPE, context);
                menuHelperClass = clazz;
                menuContextClass = context;
                createMenuContextMethod = create;
                resolveDrawerMenuItemsMethod = resolve;
                return;
            } catch (Throwable ignored) {
            }
        }
        Main.log("ExteraMenuCompat: MainMenuHelper not found", new Object[0]);
    }

    public static Object createMenuContext(int currentAccount, BaseFragment fragment) {
        resolveMenuHelper();
        if (createMenuContextMethod == null) {
            return null;
        }
        try {
            return createMenuContextMethod.invoke(null, Integer.valueOf(currentAccount), fragment);
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.createMenuContext: %s", e.getMessage());
            return null;
        }
    }

    public static int resolveDrawerMenuItemsCount(int id, Object menuContext) {
        resolveMenuHelper();
        if (resolveDrawerMenuItemsMethod == null || menuContext == null) {
            return 0;
        }
        try {
            Object value = resolveDrawerMenuItemsMethod.invoke(null, Integer.valueOf(id), menuContext);
            return value instanceof List ? ((List<?>) value).size() : 0;
        } catch (Throwable e) {
            Main.log("ExteraMenuCompat.resolveDrawerMenuItems: %s", e.getMessage());
            return 0;
        }
    }
}
