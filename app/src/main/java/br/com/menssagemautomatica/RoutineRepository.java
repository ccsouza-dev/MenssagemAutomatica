package br.com.menssagemautomatica;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class RoutineRepository {
    private static volatile RoutineRepository instance;

    private final SharedPreferences prefs;

    private RoutineRepository(Context context) {
        prefs = context.getSharedPreferences(AppConstants.PREFS_NAME, Context.MODE_PRIVATE);
        if (loadRoutines().isEmpty()) {
            saveRoutines(seedRoutines());
        }
    }

    public static RoutineRepository from(Context context) {
        if (instance == null) {
            synchronized (RoutineRepository.class) {
                if (instance == null) {
                    instance = new RoutineRepository(context.getApplicationContext());
                }
            }
        }
        return instance;
    }

    List<Routine> getRoutines() {
        return loadRoutines();
    }

    void upsertRoutine(Routine routine) {
        List<Routine> routines = loadRoutines();
        boolean replaced = false;
        for (int index = 0; index < routines.size(); index++) {
            if (routines.get(index).id.equals(routine.id)) {
                routines.set(index, routine);
                replaced = true;
                break;
            }
        }
        if (!replaced) {
            routines.add(routine);
        }
        saveRoutines(routines);
    }

    Routine routineById(String routineId) {
        for (Routine routine : loadRoutines()) {
            if (routine.id.equals(routineId)) return routine;
        }
        return null;
    }

    RoutineExecution createPendingExecution(String routineId, long nowMillis) {
        for (RoutineExecution execution : loadExecutions()) {
            if (!execution.routineId.equals(routineId)) continue;
            if (execution.status != ExecutionStatus.PENDING && execution.status != ExecutionStatus.CONFIRMED) continue;
            if (AppUtils.isSameDay(execution.scheduledAtMillis, nowMillis)) {
                return null;
            }
        }

        Routine routine = routineById(routineId);
        if (routine == null) return null;

        List<GroupExecution> groups = new ArrayList<>();
        for (GroupTarget group : routine.groups) {
            groups.add(new GroupExecution(group.id, group.name, null));
        }

        RoutineExecution execution = new RoutineExecution(
            UUID.randomUUID().toString(),
            routine.id,
            routine.name,
            routine.message,
            routine.deliveryApp,
            nowMillis,
            ExecutionStatus.PENDING,
            null,
            null,
            groups
        );

        List<RoutineExecution> updated = new ArrayList<>();
        updated.add(execution);
        updated.addAll(loadExecutions());
        saveExecutions(updated);
        return execution;
    }

    void confirmExecution(String executionId) {
        updateExecution(executionId, execution -> new RoutineExecution(
            execution.id,
            execution.routineId,
            execution.routineName,
            execution.message,
            execution.deliveryApp,
            execution.scheduledAtMillis,
            ExecutionStatus.CONFIRMED,
            System.currentTimeMillis(),
            execution.completedAtMillis,
            execution.groups
        ));
    }

    void cancelExecution(String executionId) {
        updateExecution(executionId, execution -> new RoutineExecution(
            execution.id,
            execution.routineId,
            execution.routineName,
            execution.message,
            execution.deliveryApp,
            execution.scheduledAtMillis,
            ExecutionStatus.CANCELED,
            execution.confirmedAtMillis,
            execution.completedAtMillis,
            execution.groups
        ));
    }

    void markGroupSent(String executionId, String groupId) {
        updateExecution(executionId, execution -> {
            List<GroupExecution> updatedGroups = new ArrayList<>();
            boolean completed = true;
            for (GroupExecution group : execution.groups) {
                GroupExecution updated = group;
                if (group.groupId.equals(groupId) && group.sentAtMillis == null) {
                    updated = new GroupExecution(group.groupId, group.groupName, System.currentTimeMillis());
                }
                if (updated.sentAtMillis == null) completed = false;
                updatedGroups.add(updated);
            }
            Long completedAt = completed ? System.currentTimeMillis() : execution.completedAtMillis;
            return new RoutineExecution(
                execution.id,
                execution.routineId,
                execution.routineName,
                execution.message,
                execution.deliveryApp,
                execution.scheduledAtMillis,
                completed ? ExecutionStatus.COMPLETED : ExecutionStatus.CONFIRMED,
                execution.confirmedAtMillis,
                completedAt,
                updatedGroups
            );
        });
    }

    List<RoutineExecution> getPendingAndConfirmedExecutions(String highlightedId) {
        List<RoutineExecution> result = new ArrayList<>();
        for (RoutineExecution execution : loadExecutions()) {
            if (execution.status == ExecutionStatus.PENDING || execution.status == ExecutionStatus.CONFIRMED) {
                result.add(execution);
            }
        }
        result.sort((a, b) -> {
            if (highlightedId != null) {
                if (a.id.equals(highlightedId) && !b.id.equals(highlightedId)) return -1;
                if (!a.id.equals(highlightedId) && b.id.equals(highlightedId)) return 1;
            }
            return Long.compare(b.scheduledAtMillis, a.scheduledAtMillis);
        });
        return result;
    }

    List<RoutineExecution> getHistoryExecutions() {
        List<RoutineExecution> result = new ArrayList<>();
        for (RoutineExecution execution : loadExecutions()) {
            if (execution.status == ExecutionStatus.COMPLETED || execution.status == ExecutionStatus.CANCELED) {
                result.add(execution);
            }
        }
        return result;
    }

    private interface ExecutionTransformer {
        RoutineExecution transform(RoutineExecution execution);
    }

    private void updateExecution(String executionId, ExecutionTransformer transformer) {
        List<RoutineExecution> updated = new ArrayList<>();
        for (RoutineExecution execution : loadExecutions()) {
            if (execution.id.equals(executionId)) {
                updated.add(transformer.transform(execution));
            } else {
                updated.add(execution);
            }
        }
        saveExecutions(updated);
    }

    private List<Routine> loadRoutines() {
        List<Routine> routines = new ArrayList<>();
        String json = prefs.getString(AppConstants.KEY_ROUTINES, null);
        if (json == null) return routines;

        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                routines.add(new Routine(
                    item.getString("id"),
                    item.getString("name"),
                    item.getString("message"),
                    item.getInt("hour"),
                    item.getInt("minute"),
                    AppUtils.readIntSet(item.getJSONArray("days")),
                    DeliveryApp.valueOf(item.getString("deliveryApp")),
                    readGroups(item.getJSONArray("groups")),
                    item.optBoolean("enabled", true)
                ));
            }
            return routines;
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    private List<RoutineExecution> loadExecutions() {
        List<RoutineExecution> executions = new ArrayList<>();
        String json = prefs.getString(AppConstants.KEY_EXECUTIONS, null);
        if (json == null) return executions;

        try {
            JSONArray array = new JSONArray(json);
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                executions.add(new RoutineExecution(
                    item.getString("id"),
                    item.getString("routineId"),
                    item.getString("routineName"),
                    item.getString("message"),
                    DeliveryApp.valueOf(item.getString("deliveryApp")),
                    item.getLong("scheduledAtMillis"),
                    ExecutionStatus.valueOf(item.getString("status")),
                    AppUtils.optLongOrNull(item, "confirmedAtMillis"),
                    AppUtils.optLongOrNull(item, "completedAtMillis"),
                    readExecutionGroups(item.getJSONArray("groups"))
                ));
            }
            return executions;
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
    }

    private void saveRoutines(List<Routine> routines) {
        JSONArray array = new JSONArray();
        try {
            for (Routine routine : routines) {
                JSONObject item = new JSONObject();
                item.put("id", routine.id);
                item.put("name", routine.name);
                item.put("message", routine.message);
                item.put("hour", routine.hour);
                item.put("minute", routine.minute);
                item.put("days", new JSONArray(routine.daysOfWeek));
                item.put("deliveryApp", routine.deliveryApp.name());
                item.put("enabled", routine.enabled);

                JSONArray groups = new JSONArray();
                for (GroupTarget group : routine.groups) {
                    groups.put(new JSONObject().put("id", group.id).put("name", group.name));
                }
                item.put("groups", groups);
                array.put(item);
            }
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
        prefs.edit().putString(AppConstants.KEY_ROUTINES, array.toString()).apply();
    }

    private void saveExecutions(List<RoutineExecution> executions) {
        JSONArray array = new JSONArray();
        try {
            for (RoutineExecution execution : executions) {
                JSONObject item = new JSONObject();
                item.put("id", execution.id);
                item.put("routineId", execution.routineId);
                item.put("routineName", execution.routineName);
                item.put("message", execution.message);
                item.put("deliveryApp", execution.deliveryApp.name());
                item.put("scheduledAtMillis", execution.scheduledAtMillis);
                item.put("status", execution.status.name());
                item.put("confirmedAtMillis", execution.confirmedAtMillis);
                item.put("completedAtMillis", execution.completedAtMillis);

                JSONArray groups = new JSONArray();
                for (GroupExecution group : execution.groups) {
                    JSONObject groupItem = new JSONObject();
                    groupItem.put("groupId", group.groupId);
                    groupItem.put("groupName", group.groupName);
                    groupItem.put("sentAtMillis", group.sentAtMillis);
                    groups.put(groupItem);
                }
                item.put("groups", groups);
                array.put(item);
            }
        } catch (JSONException e) {
            throw new RuntimeException(e);
        }
        prefs.edit().putString(AppConstants.KEY_EXECUTIONS, array.toString()).apply();
    }

    private List<Routine> seedRoutines() {
        List<GroupTarget> groups = new ArrayList<>();
        groups.add(new GroupTarget("grupo_motoristas", "Motoristas"));
        groups.add(new GroupTarget("grupo_expedicao", "Expedicao"));
        groups.add(new GroupTarget("grupo_conferencia", "Conferencia"));

        Set<Integer> days = new HashSet<>();
        days.add(1);
        days.add(2);
        days.add(3);
        days.add(4);
        days.add(5);
        days.add(6);

        List<Routine> routines = new ArrayList<>();
        routines.add(new Routine(
            "rotina_21h",
            "Aviso noturno",
            "Boa noite. Segue o aviso operacional de hoje. Favor confirmar leitura no grupo.",
            21,
            0,
            days,
            DeliveryApp.BUSINESS,
            groups,
            true
        ));
        return routines;
    }

    private List<GroupTarget> readGroups(JSONArray array) throws JSONException {
        List<GroupTarget> groups = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            groups.add(new GroupTarget(item.getString("id"), item.getString("name")));
        }
        return groups;
    }

    private List<GroupExecution> readExecutionGroups(JSONArray array) throws JSONException {
        List<GroupExecution> groups = new ArrayList<>();
        for (int i = 0; i < array.length(); i++) {
            JSONObject item = array.getJSONObject(i);
            groups.add(new GroupExecution(
                item.getString("groupId"),
                item.getString("groupName"),
                AppUtils.optLongOrNull(item, "sentAtMillis")
            ));
        }
        return groups;
    }
}
