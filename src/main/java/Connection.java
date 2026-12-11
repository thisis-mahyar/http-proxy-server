import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Connection implements Runnable {
    private final Socket clientSocket;
    private final BlacklistDAO blacklistDAO;
    private final CacheDAO cacheDAO;

    private final Pattern requestPattern = Pattern.compile(
            "GET (http://\\S+) HTTP/(1\\.[01])",
            Pattern.CASE_INSENSITIVE
    );

    public Connection(Socket clientSocket, BlacklistDAO blacklistDAO, CacheDAO cacheDAO) {
        this.clientSocket = clientSocket;
        this.blacklistDAO = blacklistDAO;
        this.cacheDAO = cacheDAO;
    }

    @Override
    public void run() {
        try {
            InputStream input = clientSocket.getInputStream();
            OutputStream output = clientSocket.getOutputStream();

            /*
            // FROM CLIENT TO PROXY

            GET http://example.com/index.html HTTP/1.1
            Host: example.com
            User-Agent: Mozilla/5.0
            Accept: text/html,application/xhtml+xml,application/xml;q=0.9
            Proxy-Connection: close
            Connection: close
            */

            String requestLine = readLine(input);
            Matcher requestMatcher = requestPattern.matcher(requestLine);

            if (requestMatcher.matches()) {
                String urlString = requestMatcher.group(1);
                String httpVersion = requestMatcher.group(2);

                // read and discard all remaining request headers before sending a response
                while (!readLine(input).isEmpty()) ;

                URL url = new URL(urlString);
                String host = url.getHost();
                int port = url.getPort() == -1 ? 80 : url.getPort();

                if (blacklistDAO.isBlocked(urlString)) {
                    System.out.println("YO! THIS SHIT IS BLOCKED!");
                    sendForbiddenResponse(output, httpVersion);
                } else {
                    byte[] cachedContent = cacheDAO.get(urlString);

                    if (cachedContent != null) {
                        sendCachedResponse(output, cachedContent);
                    } else {
                        Socket targetSocket;

                        try {
                            targetSocket = new Socket(host, port);
                        } catch (IOException | NumberFormatException e) {
                            sendResponse(output, httpVersion, 502, "Bad Gateway");
                            throw new RuntimeException(e);
                        }

                        try {
                            sendRequestToTarget(targetSocket, url, httpVersion);

                            byte[] responseData = forwardResponseAndCollect(targetSocket, clientSocket);
                            cacheDAO.put(urlString, responseData);
                        } finally {
                            targetSocket.close();
                        }
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        } finally { // important (close clientSocket after any request, no matter what happens to it)
            try {
                clientSocket.close();
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
        }
    }

    private String readLine(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        int current;

        while ((current = input.read()) != -1) {
            if (current == '\r') {
                input.read();
                break;
            }

            if (current == '\n') {
                break;
            }

            output.write(current);
        }

        return output.toString(StandardCharsets.ISO_8859_1);
    }

    private void sendResponse(OutputStream output, String httpVersion, int statusCode, String reason) {
        StringBuilder response = new StringBuilder();

        response.append("HTTP/")
                .append(httpVersion)
                .append(' ')
                .append(statusCode)
                .append(' ')
                .append(reason)
                .append("\r\n")
                .append("Proxy-agent: Simple/1.0\r\n")
                .append("\r\n");

        try {
            output.write(response.toString().getBytes(StandardCharsets.ISO_8859_1));
            output.flush();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private void sendRequestToTarget(Socket targetSocket, URL url, String httpVersion) {
        try {
            OutputStream output = targetSocket.getOutputStream();

            String hostHeader = url.getHost();

            String path = url.getFile();
            if (path == null || path.isEmpty()) {
                path = "/";
            }

            int port = url.getPort();
            if (port != -1 && port != 80) {
                hostHeader += ":" + port;
            }

            /*
            // FROM PROXY TO SERVER

            GET /index.html HTTP/1.1
            Host: example.com
            User-Agent: Mozilla/5.0
            Accept: text/html,application/xhtml+xml,application/xml;q=0.9
            Connection: close
            */

            String request = String.format(
                    "GET %s HTTP/%s\r\nHost: %s\r\nConnection: close\r\n\r\n",
                    path, httpVersion, hostHeader
            );

            output.write(request.getBytes(StandardCharsets.ISO_8859_1));
            output.flush();

        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // target socket is the socket in server
    private byte[] forwardResponseAndCollect(Socket targetSocket, Socket clientSocket) throws IOException {
        InputStream targetInput = targetSocket.getInputStream();
        OutputStream clientOutput = clientSocket.getOutputStream();

        ByteArrayOutputStream collectedResponse = new ByteArrayOutputStream();

        byte[] buffer = new byte[8192];
        int bytesRead;

        while ((bytesRead = targetInput.read(buffer)) != -1) {
            clientOutput.write(buffer, 0, bytesRead);
            collectedResponse.write(buffer, 0, bytesRead);
        }

        clientOutput.flush();

        return collectedResponse.toByteArray();
    }

    private void sendCachedResponse(OutputStream output, byte[] cachedContent) throws IOException {
        output.write(cachedContent);
        output.flush();
    }

    private void sendForbiddenResponse(OutputStream output, String httpVersion) throws IOException {

        try (
                InputStream htmlInputStream = Connection.class.getResourceAsStream("/html/forbidden.html")
        ) {
            if (htmlInputStream == null) {
                throw new IOException("Forbidden HTML file was not found.");
            }

            byte[] body = htmlInputStream.readAllBytes();

            StringBuilder responseHeaders = new StringBuilder();

            responseHeaders
                    .append("HTTP/")
                    .append(httpVersion)
                    .append(" 403 Forbidden\r\n")
                    .append("Content-Type: text/html; charset=UTF-8\r\n")
                    .append("Content Length: ")
                    .append(body.length)
                    .append("\r\n")
                    .append("Connection: close\r\n")
                    .append("\r\n");

            output.write(responseHeaders.toString().getBytes(StandardCharsets.ISO_8859_1));
            output.write(body);
            output.flush();
        }
    }
}






















