import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;

public class Main {
    public static void main(String[] args) {
        BlacklistDAO blacklistDAO = new BlacklistDAO("jdbc:sqlite:identifier.sqlite");
        CacheDAO cacheDAO = new CacheDAO("jdbc:sqlite:identifier.sqlite");

        try (ServerSocket serverSocket = new ServerSocket(5555)) {
            System.out.println("PROXY SERVER STARTED ON PORT 5555");

            while (true) {
                Socket socket = serverSocket.accept();
                System.out.println("NEW CONNECTION FROM: " + socket.getRemoteSocketAddress());

                new Thread(new Connection(socket, blacklistDAO, cacheDAO)).start();
            }
        } catch (IOException e) {
            throw new RuntimeException();
        }
    }
}