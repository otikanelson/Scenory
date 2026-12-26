module com.example.scenory {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.desktop; // Java2D for drawing, ImageIO for PNG and GIF
    requires com.fasterxml.jackson.databind;

    opens com.example.scenory to javafx.fxml;
    opens com.example.scenory.controller to javafx.fxml;

    exports com.example.scenory;
}
