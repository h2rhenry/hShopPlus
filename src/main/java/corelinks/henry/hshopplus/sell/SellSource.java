package corelinks.henry.hshopplus.sell;

import java.util.List;
import org.bukkit.entity.Player;

public interface SellSource {

    List<SourceEntry> entries();

    boolean take(List<SourceEntry> entries);

    void restore(Player player, List<SourceEntry> entries);
}
