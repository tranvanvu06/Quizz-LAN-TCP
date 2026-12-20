package components;
import javafx.scene.control.*;import javafx.scene.layout.*;import javafx.geometry.Insets;import java.util.*;import java.util.function.*;
/** Filters detached, already workspace-scoped models; never opens JDBC on FX. */
public final class CatalogToolbar extends VBox {
 private final TextField search=new TextField();private final Label total=new Label();private final List<javafx.scene.Node> cards;private final Function<javafx.scene.Node,String> name;private final ToLongFunction<javafx.scene.Node> count;
 public CatalogToolbar(FlowPane pane,Function<javafx.scene.Node,String> name,ToLongFunction<javafx.scene.Node> count,String noun){super(6);this.name=name;this.count=count;cards=List.copyOf(pane.getChildren());search.setPromptText("Tìm theo tên hoặc mã…");search.setPrefWidth(300);getChildren().addAll(new HBox(12,search,total),new Label("Danh sách đang hoạt động · "+noun));setPadding(new Insets(8,20,0,20));search.textProperty().addListener((o,a,b)->filter(pane,noun));filter(pane,noun);}
 private void filter(FlowPane pane,String noun){String q=search.getText().toLowerCase(Locale.ROOT).trim();var visible=cards.stream().filter(n->name.apply(n).toLowerCase(Locale.ROOT).contains(q)).toList();pane.getChildren().setAll(visible);total.setText(visible.size()+" mục · "+visible.stream().mapToLong(count).sum()+" "+noun);}
 public static String labels(javafx.scene.Node n){StringJoiner all=new StringJoiner(" ");if(n instanceof Label l)all.add(l.getText());if(n instanceof javafx.scene.Parent p)for(var c:p.getChildrenUnmodifiable())all.add(labels(c));return all.toString();}
}
