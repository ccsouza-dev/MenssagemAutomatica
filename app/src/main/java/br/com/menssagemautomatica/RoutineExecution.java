package br.com.menssagemautomatica;

import java.util.List;

public class RoutineExecution {
    public final String id;
    public final String routineId;
    public final String routineName;
    public final String message;
    public final DeliveryApp deliveryApp;
    public final long scheduledAtMillis;
    public final ExecutionStatus status;
    public final Long confirmedAtMillis;
    public final Long completedAtMillis;
    public final List<GroupExecution> groups;

    public RoutineExecution(String id, String routineId, String routineName, String message,
                            DeliveryApp deliveryApp, long scheduledAtMillis, ExecutionStatus status,
                            Long confirmedAtMillis, Long completedAtMillis, List<GroupExecution> groups) {
        this.id = id;
        this.routineId = routineId;
        this.routineName = routineName;
        this.message = message;
        this.deliveryApp = deliveryApp;
        this.scheduledAtMillis = scheduledAtMillis;
        this.status = status;
        this.confirmedAtMillis = confirmedAtMillis;
        this.completedAtMillis = completedAtMillis;
        this.groups = groups;
    }
}
