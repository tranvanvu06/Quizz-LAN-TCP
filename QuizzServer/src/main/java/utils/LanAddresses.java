package utils;

import java.net.*;
import java.util.*;
public final class LanAddresses {
    private LanAddresses() { }
    public static List<String> candidates() {
        List<String> addresses = new ArrayList<>();
        try {
            for (NetworkInterface network : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                String name=network.getName().toLowerCase(Locale.ROOT);
                if (!network.isUp() || network.isLoopback() || network.isVirtual() || network.isPointToPoint()
                        || name.matches("(?:tun|tap|wg|tailscale|zt|docker|br-|virbr|veth|ppp).*")) continue;
                for (InetAddress address : Collections.list(network.getInetAddresses()))
                    if (address instanceof Inet4Address && address.isSiteLocalAddress())
                        addresses.add(address.getHostAddress()+" ("+network.getName()+")");
            }
        } catch (SocketException ignored) { }
        addresses.sort(Comparator.comparingInt((String s) -> s.matches(".*\\((?:en|eth|wl).*\\)") ? 0 : 1).thenComparing(s -> s));
        return addresses;
    }
    public static String describe(int port) {
        String suffix=port>0 ? ":"+port : " (cổng sẽ chọn bên dưới)";
        List<String> addresses=candidates();
        return "Cùng máy: 127.0.0.1"+suffix+"\nHai máy LAN: "+(addresses.isEmpty()
                ? "chưa tìm thấy IPv4 LAN trên Ethernet/Wi-Fi; kiểm tra kết nối mạng."
                : String.join("; ", addresses.stream().map(s -> s.replace(" (",suffix+" (")).toList()))
                +"\nChọn địa chỉ cùng mạng với Client; đã bỏ các interface VPN/ảo nhận diện được.";
    }
}
