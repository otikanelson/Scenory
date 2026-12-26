package com.example.scenory.view.components;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;

/** A few choices side by side in one bar, of which exactly one is always chosen. */
public class ChoiceBar<T> extends HBox {

    private final ObjectProperty<T> value = new SimpleObjectProperty<>();
    private final Map<T, ToggleButton> buttons = new LinkedHashMap<>();

    @SafeVarargs
    public ChoiceBar(Function<T, String> label, T... choices) {
        getStyleClass().add("choice-bar");
        ToggleGroup group = new ToggleGroup();
        for (T choice : choices) {
            ToggleButton button = new ToggleButton(label.apply(choice));
            button.getStyleClass().add("choice");
            button.setToggleGroup(group);
            button.setMinWidth(USE_PREF_SIZE);
            button.setOnAction(event -> {
                button.setSelected(true); // clicking the chosen one again would otherwise clear it
                value.set(choice);
            });
            buttons.put(choice, button);
            getChildren().add(button);
        }
        value.addListener((observable, before, after) -> buttons.get(after).setSelected(true));
        value.set(choices[0]);
        setMaxWidth(USE_PREF_SIZE);
    }

    public ObjectProperty<T> valueProperty() {
        return value;
    }

    public T getValue() {
        return value.get();
    }

    public void setValue(T choice) {
        value.set(choice);
    }
}
