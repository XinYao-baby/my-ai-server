import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

public class SimpleAIServer {
    // 你的 API Key（换成你自己的）
    static final String API_KEY = "sk-f74be314586045f0a4a765ae2d4811d3";

    public static void main(String[] args) throws IOException {
        // 创建 Web 服务器，监听 8080 端口
        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);

        // 当访问 /chat 时，调用 ChatHandler
        server.createContext("/chat", new ChatHandler());

        // 启动服务器
        server.setExecutor(null);
        server.start();

        System.out.println("========================================");
        System.out.println("✅ 服务器已启动！");
        System.out.println("📱 手机访问：http://192.168.0.4:8080/chat?question=你好");
        System.out.println("💻 电脑访问：http://localhost:8080/chat?question=你好");
        System.out.println("🛑 按 Ctrl+C 停止服务器");
        System.out.println("========================================");
    }

    static class ChatHandler implements HttpHandler {
        @Override
        public void handle(HttpExchange exchange) throws IOException {
            try {
                String requestMethod = exchange.getRequestMethod();
                String query = exchange.getRequestURI().getQuery();

                // 如果是 GET 请求，显示网页界面
                if ("GET".equals(requestMethod)) {
                    String question = "";
                    String answer = "";

                    // 如果有参数 question=xxx，就调用AI
                    if (query != null && query.startsWith("question=")) {
                        question = query.substring(9);
                        // 处理中文编码
                        question = java.net.URLDecoder.decode(question, "UTF-8");
                        System.out.println("收到问题：" + question);
                        answer = callDeepSeek(question);
                        System.out.println("返回回答：" + answer);
                    }

                    // 返回HTML页面
                    String html = "<!DOCTYPE html>\n" +
                            "<html>\n" +
                            "<head>\n" +
                            "    <meta charset=\"UTF-8\">\n" +
                            "    <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                            "    <title>我的AI助手</title>\n" +
                            "    <style>\n" +
                            "        body { font-family: Arial; padding: 20px; max-width: 600px; margin: 0 auto; }\n" +
                            "        input { width: 70%; padding: 10px; font-size: 16px; }\n" +
                            "        button { padding: 10px 20px; font-size: 16px; background-color: #007bff; color: white; border: none; }\n" +
                            "        .answer { margin-top: 20px; padding: 15px; background-color: #f0f0f0; border-radius: 10px; }\n" +
                            "        .loading { color: gray; }\n" +
                            "    </style>\n" +
                            "</head>\n" +
                            "<body>\n" +
                            "    <h1>🤖 AI助手</h1>\n" +
                            "    <div>\n" +
                            "        <input type=\"text\" id=\"question\" placeholder=\"输入你的问题...\" value=\"" + escapeHtml(question) + "\">\n" +
                            "        <button onclick=\"sendQuestion()\">发送</button>\n" +
                            "    </div>\n" +
                            "    <div id=\"answer\" class=\"answer\">" + (answer.isEmpty() ? "等待你的问题..." : escapeHtml(answer)) + "</div>\n" +
                            "    <script>\n" +
                            "        function sendQuestion() {\n" +
                            "            var question = document.getElementById('question').value;\n" +
                            "            if (!question) return;\n" +
                            "            var answerDiv = document.getElementById('answer');\n" +
                            "            answerDiv.innerHTML = '<span class=\"loading\">🤔 AI思考中...</span>';\n" +
                            "            fetch('/chat?question=' + encodeURIComponent(question))\n" +
                            "                .then(response => response.text())\n" +
                            "                .then(data => {\n" +
                            "                    answerDiv.innerHTML = data;\n" +
                            "                })\n" +
                            "                .catch(error => {\n" +
                            "                    answerDiv.innerHTML = '出错了: ' + error;\n" +
                            "                });\n" +
                            "        }\n" +
                            "        // 按回车键也能发送\n" +
                            "        document.getElementById('question').addEventListener('keypress', function(e) {\n" +
                            "            if (e.key === 'Enter') sendQuestion();\n" +
                            "        });\n" +
                            "    </script>\n" +
                            "</body>\n" +
                            "</html>";

                    exchange.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
                    byte[] responseBytes = html.getBytes(StandardCharsets.UTF_8);
                    exchange.sendResponseHeaders(200, responseBytes.length);
                    exchange.getResponseBody().write(responseBytes);
                    exchange.getResponseBody().close();
                }
            } catch (Exception e) {
                e.printStackTrace();
                String errorResponse = "服务器内部错误：" + e.getMessage();
                exchange.sendResponseHeaders(500, errorResponse.getBytes(StandardCharsets.UTF_8).length);
                exchange.getResponseBody().write(errorResponse.getBytes(StandardCharsets.UTF_8));
                exchange.getResponseBody().close();
            }
        }

        private static String escapeHtml(String text) {
            if (text == null) return "";
            return text.replace("&", "&amp;")
                    .replace("<", "&lt;")
                    .replace(">", "&gt;")
                    .replace("\"", "&quot;");
        }
    }

    static String callDeepSeek(String question) throws Exception {
        String json = "{\"model\": \"deepseek-chat\", \"messages\": [{\"role\": \"user\", \"content\": \"" + question + "\"}]}";

        HttpClient client = HttpClient.newHttpClient();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("https://api.deepseek.com/v1/chat/completions"))
                .header("Authorization", "Bearer " + API_KEY)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json))
                .build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        // 提取 AI 的回答
        String fullResponse = response.body();
        String searchFor = "\"content\":\"";
        int startIndex = fullResponse.indexOf(searchFor);
        if (startIndex != -1) {
            startIndex = startIndex + searchFor.length();
            int endIndex = fullResponse.indexOf("\"", startIndex);
            if (endIndex != -1) {
                String answer = fullResponse.substring(startIndex, endIndex);
                return answer.replace("\\\"", "\"");
            }
        }
        return "出错了，请稍后再试";
    }
}
