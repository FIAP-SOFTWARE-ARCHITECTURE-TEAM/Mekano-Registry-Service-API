package com.fiap.mekano.registry.rest.os;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** OS e login de servico falsos, por HTTP real, para exercitar o cliente REST e o token (RN-031). */
public class OsStub implements QuarkusTestResourceLifecycleManager {

    public static final String SEGREDO = "segredo-de-teste";
    public static final String TOKEN = "token-service-registry";

    public static volatile int statusLogin;
    public static volatile int statusOs;
    public static volatile String corpoOs;
    /** "query | Authorization" de cada consulta recebida pela OS. */
    public static final List<String> consultas = new CopyOnWriteArrayList<>();
    public static final List<String> corposLogin = new CopyOnWriteArrayList<>();

    private HttpServer servidor;

    public static void reiniciar() {
        statusLogin = 200;
        statusOs = 200;
        corpoOs = "{\"existe\":false,\"total\":0}";
        consultas.clear();
    }

    @Override
    public Map<String, String> start() {
        reiniciar();
        try {
            servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        servidor.createContext("/auth/token/servico", troca -> {
            corposLogin.add(new String(troca.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            // expires_in menor que a margem de cache: cada consulta faz login e o teste controla o resultado
            responder(troca, statusLogin, "{\"access_token\":\"" + TOKEN + "\",\"expires_in\":1}");
        });
        servidor.createContext("/api/v1/internal/os/nao-encerradas", troca -> {
            consultas.add(troca.getRequestURI().getQuery() + " | "
                    + troca.getRequestHeaders().getFirst("Authorization"));
            responder(troca, statusOs, corpoOs);
        });
        servidor.start();
        String url = "http://127.0.0.1:" + servidor.getAddress().getPort();
        return Map.of("quarkus.rest-client.auth-api.url", url,
                "quarkus.rest-client.os-api.url", url + "/api/v1",
                "mekano.auth.service-secret", SEGREDO);
    }

    private static void responder(HttpExchange troca, int status, String corpo) throws IOException {
        byte[] bytes = corpo.getBytes(StandardCharsets.UTF_8);
        troca.getResponseHeaders().add("Content-Type", "application/json");
        troca.sendResponseHeaders(status, bytes.length);
        troca.getResponseBody().write(bytes);
        troca.close();
    }

    @Override
    public void stop() {
        if (servidor != null) {
            servidor.stop(0);
        }
    }
}
