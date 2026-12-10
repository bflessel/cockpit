package dev.cockpit.api.shared;

public interface ChangeNotifier {

    void changed(String topic);
}
