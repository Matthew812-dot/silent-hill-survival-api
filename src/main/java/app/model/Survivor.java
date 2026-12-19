package app.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

@Entity
public class Survivor {
    private static final int SPRINT_COST = 40;
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;
    @Column(updatable = false, nullable = false)
    private String accountLogin;
    private String name;
    private int health;
    private int stamina;

    protected Survivor() {}

    public int getId() {
        return id;
    }

    public Survivor(String name){
        this.name= name;
        this.health=100;
        this.stamina=100;

    }
    public void assignAccount(String login) {
        if (accountLogin != null) {
            throw new IllegalStateException("Survivor already belongs to an account");
        }
        accountLogin = login;
    }

    public String getName(){
        return name;
    }

    public int getHealth() {
        return health;
    }

    public int getStamina() {
        return stamina;
    }

    public void healHealth(int amount) {
        if (amount<=0) {
            return;
        }
        health= Math.min(100, health+amount);
    }
    public void restoreStamina(int amount){
        if (amount<=0){
            return;
        }
        stamina=Math.min(100, stamina+amount);
    }
    public boolean sprint() {
        if (health <= 0 || stamina < SPRINT_COST) {
            return false;
        }

        stamina -= SPRINT_COST;
        return true;
    }

    public void takeDamage(int amount){
        if (amount>0){
            health=Math.max(0, health-amount);
        }

    }
    public void setName(String name) {
        this.name = name;
    }

}

