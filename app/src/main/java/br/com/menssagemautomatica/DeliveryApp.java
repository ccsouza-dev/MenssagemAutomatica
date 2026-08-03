package br.com.menssagemautomatica;

public enum DeliveryApp {
    WHATSAPP("WhatsApp", "com.whatsapp", "whatsapp"),
    BUSINESS("WhatsApp Business", "com.whatsapp.w4b", "whatsapp-business");

    public final String label;
    public final String packageName;
    public final String uriScheme;

    DeliveryApp(String label, String packageName, String uriScheme) {
        this.label = label;
        this.packageName = packageName;
        this.uriScheme = uriScheme;
    }
}
