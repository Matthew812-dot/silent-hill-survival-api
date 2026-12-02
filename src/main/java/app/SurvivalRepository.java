package app;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Repository;

@Repository
public class SurvivalRepository {
    private final Map<Integer, Survivor> survivors = new LinkedHashMap<>();
    private final Map<Integer, Item> items = new LinkedHashMap<>();
    private final Map<Integer, List<Integer>> inventories = new LinkedHashMap<>();
    private int nextSurvivorId = 1;
    private int nextItemId = 1;

    int addSurvivor(Survivor survivor) {
        int id = nextSurvivorId++;
        survivors.put(id, survivor);
        inventories.put(id, new ArrayList<>());
        return id;
    }

    int addItem(Item item) {
        int id = nextItemId++;
        items.put(id, item);
        return id;
    }

    Survivor findSurvivor(int id) {
        return survivors.get(id);
    }

    Item findItem(int id) {
        return items.get(id);
    }

    Map<Integer, Survivor> survivors() {
        return new LinkedHashMap<>(survivors);
    }

    Map<Integer, Item> items() {
        return new LinkedHashMap<>(items);
    }

    List<Integer> inventory(int survivorId) {
        return inventories.get(survivorId);
    }

    Collection<List<Integer>> inventories() {
        return inventories.values();
    }

    void replaceItem(int id, Item item) {
        items.put(id, item);
    }

    boolean removeItem(int id) {
        return items.remove(id) != null;
    }

    void removeSurvivor(int id) {
        survivors.remove(id);
        inventories.remove(id);
    }
}
