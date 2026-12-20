package statistics;
import java.nio.file.*;import java.nio.charset.StandardCharsets;import java.util.*;import com.fasterxml.jackson.databind.node.ObjectNode;
public final class StatisticsCsv {
 private StatisticsCsv(){}
 public static String cell(String text){if(text==null)text="";String trim=text.stripLeading();if(!trim.isEmpty()&&"=+-@\t\r\n".indexOf(trim.charAt(0))>=0||!text.isEmpty()&&"\t\r\n".indexOf(text.charAt(0))>=0)text="'"+text;return "\""+text.replace("\"","\"\"")+"\"";}
 public static void write(Path path,List<ObjectNode> rows,String description)throws Exception{var keys=new LinkedHashSet<String>();for(var row:rows)row.fieldNames().forEachRemaining(keys::add);try(var w=Files.newBufferedWriter(path,StandardCharsets.UTF_8)){w.write('\ufeff');w.write(keys.stream().map(StatisticsCsv::cell).collect(java.util.stream.Collectors.joining(","))+"\r\n");for(var r:rows){var values=new ArrayList<String>();for(String k:keys)values.add(cell(r.path(k).isMissingNode()||r.path(k).isNull()?"":r.path(k).asText()));w.write(String.join(",",values)+"\r\n");}}Files.writeString(path.resolveSibling(path.getFileName()+".metadata.txt"),description,StandardCharsets.UTF_8);}
}
