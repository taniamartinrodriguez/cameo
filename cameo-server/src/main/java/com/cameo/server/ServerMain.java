package com.cameo.server;

import com.cameo.server.api.CameoHttpServer;
import com.cameo.server.service.RoomManager;
import com.cameo.server.tmdb.DemoMovieRepository;
import com.cameo.server.tmdb.MovieRepository;
import com.cameo.server.tmdb.TmdbCache;
import com.cameo.server.tmdb.TmdbClient;
import java.net.InetSocketAddress;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.function.UnaryOperator;

/** Punto de entrada del servidor: {@code [--demo] [--port N] [--host H]}. */
public final class ServerMain {
    static final int DEFAULT_PORT = 8080;
    static final String DEFAULT_HOST = "0.0.0.0";

    record Config(boolean demo, int port, String host) { }

    private ServerMain() { }

    static Config parseArgs(String[] args) {
        boolean demo = false;
        int port = DEFAULT_PORT;
        String host = DEFAULT_HOST;
        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--demo" -> demo = true;
                case "--port" -> {
                    if (++i >= args.length) throw new IllegalArgumentException("--port necesita un valor");
                    try {
                        port = Integer.parseInt(args[i]);
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("Puerto inválido: " + args[i]);
                    }
                    if (port < 0 || port > 65535) throw new IllegalArgumentException("Puerto inválido: " + port);
                }
                case "--host" -> {
                    if (++i >= args.length) throw new IllegalArgumentException("--host necesita un valor");
                    host = args[i];
                }
                default -> throw new IllegalArgumentException("Argumento desconocido: " + args[i]);
            }
        }
        return new Config(demo, port, host);
    }

    /** Demo → repositorio en memoria; si no, TmdbClient (clave de TMDB_API_KEY) envuelto en TmdbCache. */
    static MovieRepository buildRepository(Config config, UnaryOperator<String> env) {
        if (config.demo()) {
            return new DemoMovieRepository();
        }
        try {
            HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
            return new TmdbCache(TmdbClient.fromEnvironment(env, http));
        } catch (IllegalStateException e) {
            throw new IllegalStateException(
                    e.getMessage() + ". Defínela o arranca el servidor con --demo para usar datos de ejemplo.", e);
        }
    }

    public static void main(String[] args) throws Exception {
        MovieRepository repository;
        Config config;
        try {
            config = parseArgs(args);
            repository = buildRepository(config, System::getenv);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.err.println("Error: " + e.getMessage());
            System.err.println("Uso: ServerMain [--demo] [--port N] [--host H]");
            System.exit(1);
            return;
        }
        CameoHttpServer server = new CameoHttpServer(new RoomManager(), repository,
                new InetSocketAddress(config.host(), config.port()));
        server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        System.out.println("CAMEO escuchando en http://" + config.host() + ":" + server.getPort()
                + (config.demo() ? " (modo demo)" : ""));
    }
}
