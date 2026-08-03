package br.com.menssagemautomatica;

public class GroupExecution {
    public final String groupId;
    public final String groupName;
    public final Long sentAtMillis;

    public GroupExecution(String groupId, String groupName, Long sentAtMillis) {
        this.groupId = groupId;
        this.groupName = groupName;
        this.sentAtMillis = sentAtMillis;
    }
}
