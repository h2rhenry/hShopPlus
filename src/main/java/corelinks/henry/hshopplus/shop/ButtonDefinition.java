package corelinks.henry.hshopplus.shop;

import corelinks.henry.hshopplus.item.ItemSpec;
import java.util.List;

public record ButtonDefinition(String id, List<Integer> slots, ItemSpec icon, String permission, String denyMessage,
                               Role role, List<MenuAction> actions, List<MenuAction> leftActions,
                               List<MenuAction> rightActions) {

    public enum Role {
        NORMAL, PREVIOUS, NEXT
    }

    public ButtonDefinition {
        slots = List.copyOf(slots);
        actions = List.copyOf(actions);
        leftActions = List.copyOf(leftActions);
        rightActions = List.copyOf(rightActions);
    }
}
