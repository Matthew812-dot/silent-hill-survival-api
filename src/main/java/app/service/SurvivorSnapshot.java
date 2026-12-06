package app.service;

import app.model.Survivor;

public record SurvivorSnapshot(int id, String name, int health, int stamina) {
    static SurvivorSnapshot from(int id, Survivor survivor) {
        return new SurvivorSnapshot(id, survivor.getName(), survivor.getHealth(), survivor.getStamina());
    }
}
