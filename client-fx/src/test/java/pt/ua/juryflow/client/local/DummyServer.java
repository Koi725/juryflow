package pt.ua.juryflow.client.local;

import com.sun.net.httpserver.HttpServer;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Child process for tests: answers /api/health on $SERVER_PORT and runs until killed. Args: "die" exits at once. */
public final class DummyServer {
    public static void main(String[] args) throws Exception {
        if (args.length > 0 && args[0].equals("die")) {
            System.err.println("Connection to localhost:5432 refused. Check that the hostname and port are correct");
            System.exit(3);
        }
        if (args.length > 0 && args[0].equals("silent")) {
            Thread.sleep(600_000);
        }
        int port = Integer.parseInt(System.getenv("SERVER_PORT"));
        HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        server.createContext("/api/health", ex -> {
            byte[] body = "{\"status\":\"UP\",\"database\":\"UP\",\"version\":\"9.9.9\"}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(200, body.length);
            ex.getResponseBody().write(body);
            ex.close();
        });
        server.start();
        System.out.println("dummy server up on " + port + " db=" + System.getenv("DB_URL"));
        Thread.sleep(600_000);
    }
}
