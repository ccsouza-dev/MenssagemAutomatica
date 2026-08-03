package br.com.menssagemautomatica;

import java.util.List;
import java.util.Set;

public class Routine {
    public final String id;
    public final String name;
    public final String message;
    public final int hour;
    public final int minute;
    public final Set<Integer> daysOfWeek;
    public final DeliveryApp deliveryApp;
    public final List<GroupTarget> groups;
    public final boolean enabled;

    public Routine(String id, String name, String message, int hour, int minute, Set<Integer> daysOfWeek,
                   DeliveryApp deliveryApp, List<GroupTarget> groups, boolean enabled) {
        this.id = id;
        this.name = name;
        this.message = message;
        this.hour = hour;
        this.minute = minute;
        this.daysOfWeek = daysOfWeek;
        this.deliveryApp = deliveryApp;
        this.groups = groups;
        this.enabled = enabled;
    }
}
