package app.repository;

import app.model.EnergyDrink;
import app.model.Item;
import app.model.Medkit;
import app.model.Survivor;
import jakarta.persistence.*;

@Entity
@Table(name = "inventory_item")
public class StoredItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(updatable = false, nullable = false)
    private String accountLogin;
    private String kind;
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "owner_id")
    private Survivor owner;

    protected StoredItem() {}

    StoredItem(Item item, String accountLogin) {
        this.accountLogin = accountLogin;
        setItem(item);
    }

    int id() {
        return id;
    }

    Item item() {
        return switch (kind) {
            case "Medkit" -> new Medkit();
            case "EnergyDrink" -> new EnergyDrink();
            default -> throw new IllegalStateException("Unknown stored item: " + kind);
        };
    }

    void setItem(Item item) {
        kind = item.getName();
    }

    Survivor owner() {
        return owner;
    }

    void assign(Survivor survivor) {
        owner = survivor;
    }
}
