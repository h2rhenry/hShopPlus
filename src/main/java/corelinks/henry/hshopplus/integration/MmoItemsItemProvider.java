package corelinks.henry.hshopplus.integration;

import corelinks.henry.hshopplus.item.ItemProvider;
import corelinks.henry.hshopplus.item.ItemSpec;
import corelinks.henry.hshopplus.util.Inventories;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.inventory.ItemStack;

public final class MmoItemsItemProvider implements ItemProvider {

    public static final String ID = "MMOITEMS";

    private final Logger logger;
    private final Object plugin;
    private final Object typeManager;
    private final Method getItem;
    private final Method managerGet;
    private final Method getId;
    private final Method getTypeName;
    private final Method getTypeObject;
    private final Method typeObjectId;

    private MmoItemsItemProvider(Logger logger, Object plugin, Object typeManager, Method getItem, Method managerGet,
                                 Method getId, Method getTypeName, Method getTypeObject, Method typeObjectId) {
        this.logger = logger;
        this.plugin = plugin;
        this.typeManager = typeManager;
        this.getItem = getItem;
        this.managerGet = managerGet;
        this.getId = getId;
        this.getTypeName = getTypeName;
        this.getTypeObject = getTypeObject;
        this.typeObjectId = typeObjectId;
    }

    public static MmoItemsItemProvider create(Logger logger) throws ReflectiveOperationException {
        Class<?> main = Class.forName("net.Indyuce.mmoitems.MMOItems");
        Class<?> type = Class.forName("net.Indyuce.mmoitems.api.Type");
        Field pluginField = main.getField("plugin");
        Object plugin = pluginField.get(null);
        Object typeManager = main.getMethod("getTypes").invoke(plugin);
        Method managerGet = typeManager.getClass().getMethod("get", String.class);
        Method getItem = main.getMethod("getItem", type, String.class);
        Method getId = main.getMethod("getID", ItemStack.class);
        Method getTypeName = null;
        Method getTypeObject = null;
        Method typeObjectId = null;
        try {
            getTypeName = main.getMethod("getTypeName", ItemStack.class);
        } catch (NoSuchMethodException exception) {
            getTypeObject = main.getMethod("getType", ItemStack.class);
            typeObjectId = type.getMethod("getId");
        }
        return new MmoItemsItemProvider(logger, plugin, typeManager, getItem, managerGet, getId, getTypeName,
                getTypeObject, typeObjectId);
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public boolean isAvailable() {
        return Bukkit.getPluginManager().isPluginEnabled("MMOItems");
    }

    @Override
    public boolean cacheable() {
        return false;
    }

    @Override
    public Optional<ItemStack> create(ItemSpec spec, int amount) {
        String typeId = spec.options().get("item-type");
        String itemId = spec.options().get("item-id");
        if (typeId == null || itemId == null) {
            return Optional.empty();
        }
        try {
            Object type = managerGet.invoke(typeManager, typeId.toUpperCase(Locale.ROOT));
            if (type == null) {
                return Optional.empty();
            }
            Object result = getItem.invoke(plugin, type, itemId.toUpperCase(Locale.ROOT));
            if (!(result instanceof ItemStack stack) || Inventories.isEmpty(stack)) {
                return Optional.empty();
            }
            stack.setAmount(Math.max(1, Math.min(amount, stack.getMaxStackSize())));
            return Optional.of(stack);
        } catch (ReflectiveOperationException | RuntimeException exception) {
            logger.log(Level.WARNING, "MMOItems failed to generate " + typeId + ":" + itemId, exception);
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> identify(ItemStack stack) {
        if (Inventories.isEmpty(stack)) {
            return Optional.empty();
        }
        try {
            Object id = getId.invoke(null, stack);
            if (id == null || id.toString().isBlank()) {
                return Optional.empty();
            }
            String typeName;
            if (getTypeName != null) {
                Object name = getTypeName.invoke(null, stack);
                typeName = name == null ? "" : name.toString();
            } else {
                Object type = getTypeObject.invoke(null, stack);
                typeName = type == null ? "" : String.valueOf(typeObjectId.invoke(type));
            }
            if (typeName.isBlank()) {
                return Optional.empty();
            }
            return Optional.of(identity(typeName, id.toString()));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            return Optional.empty();
        }
    }

    @Override
    public Optional<String> identityOf(ItemSpec spec) {
        String typeId = spec.options().get("item-type");
        String itemId = spec.options().get("item-id");
        if (typeId == null || itemId == null) {
            return Optional.empty();
        }
        return Optional.of(identity(typeId, itemId));
    }

    private static String identity(String type, String id) {
        return ID + ":" + type.toUpperCase(Locale.ROOT) + ":" + id.toUpperCase(Locale.ROOT);
    }
}
