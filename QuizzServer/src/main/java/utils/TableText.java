package utils;

import javafx.scene.control.*;
import javafx.scene.text.Text;

/** Variable-height question cells: long content stays readable when the table narrows. */
public final class TableText {
    private TableText() { }
    public static <T> void wrap(TableColumn<T,String> column) {
        column.setMinWidth(200);
        column.setCellFactory(c -> new TableCell<>() {
            private final Text text = new Text();
            { text.wrappingWidthProperty().bind(c.widthProperty().subtract(22));
              setStyle("-fx-alignment: CENTER_LEFT; -fx-padding: 6px;"); }
            @Override protected void updateItem(String value, boolean empty) {
                super.updateItem(value,empty); setText(null);
                text.setText(empty || value == null ? "" : value);
                setGraphic(empty ? null : text);
            }
        });
    }
}
