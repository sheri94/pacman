module com.example.core {
    requires javafx.controls;
    requires javafx.fxml;
            
                            
    opens com.example.core to javafx.fxml;
    exports com.example.core;
}