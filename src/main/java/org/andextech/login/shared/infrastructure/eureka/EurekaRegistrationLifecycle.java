package org.andextech.login.shared.infrastructure.eureka;

import io.quarkus.runtime.StartupEvent;
import io.quarkus.scheduler.Scheduled;
import io.vertx.core.json.JsonObject;
import jakarta.annotation.PreDestroy;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Registro y heartbeat opcional en Eureka cuando login.eureka.enabled=true.
 */
@ApplicationScoped
public class EurekaRegistrationLifecycle {

    private static final Logger LOG = Logger.getLogger(EurekaRegistrationLifecycle.class);
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final AtomicBoolean registered = new AtomicBoolean(false);

    @ConfigProperty(name = "login.eureka.enabled", defaultValue = "false")
    boolean enabled;

    @ConfigProperty(name = "login.eureka.server-url")
    String eurekaServerUrl;

    @ConfigProperty(name = "login.eureka.instance-host")
    String instanceHost;

    @ConfigProperty(name = "login.eureka.instance-port")
    int instancePort;

    @ConfigProperty(name = "login.eureka.service-id")
    String serviceId;

    void onStart(@Observes StartupEvent event) {
        if (!enabled) {
            return;
        }
        synchronizeRegistration();
    }

    @Scheduled(every = "${login.eureka.registration-interval:25s}", concurrentExecution = Scheduled.ConcurrentExecution.SKIP)
    void synchronizeRegistration() {
        if (!enabled) {
            return;
        }
        if (registered.get() && heartbeat()) {
            return;
        }
        register();
    }

    @PreDestroy
    void deregister() {
        if (!enabled || !registered.get()) {
            return;
        }
        try {
            int status = send(HttpRequest.newBuilder(instanceUri()).DELETE().build());
            if (isSuccess(status)) {
                LOG.infov("Deregistered {0} from Eureka", serviceId);
            }
        } catch (Exception exception) {
            LOG.warnv("Could not deregister {0} from Eureka: {1}", serviceId, exception.getMessage());
        }
    }

    private void register() {
        try {
            String host = effectiveInstanceHost();
            JsonObject instance = new JsonObject()
                    .put("instanceId", host + ':' + instancePort)
                    .put("hostName", host)
                    .put("app", serviceId)
                    .put("ipAddr", resolveInstanceIpAddress(host))
                    .put("vipAddress", serviceId)
                    .put("status", "UP")
                    .put("port", new JsonObject().put("$", instancePort).put("@enabled", "true"))
                    .put("securePort", new JsonObject().put("$", 443).put("@enabled", "false"))
                    .put("dataCenterInfo", new JsonObject()
                            .put("@class", "com.netflix.appinfo.InstanceInfo$DefaultDataCenterInfo")
                            .put("name", "MyOwn"))
                    .put("leaseInfo", new JsonObject()
                            .put("renewalIntervalInSecs", 25)
                            .put("durationInSecs", 90));

            HttpRequest request = HttpRequest.newBuilder(appUri())
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(new JsonObject().put("instance", instance).encode()))
                    .build();

            int status = send(request);
            if (isSuccess(status)) {
                registered.set(true);
                LOG.infov("Registered {0} in Eureka as {1}:{2}", serviceId, host, instancePort);
            } else {
                registered.set(false);
                LOG.warnv("Eureka rejected registration for {0} with HTTP {1}", serviceId, status);
            }
        } catch (Exception exception) {
            registered.set(false);
            LOG.warnv("Eureka is not available for {0}: {1}", serviceId, exception.getMessage());
        }
    }

    private boolean heartbeat() {
        try {
            int status = send(HttpRequest.newBuilder(instanceUri())
                    .timeout(Duration.ofSeconds(5))
                    .PUT(HttpRequest.BodyPublishers.noBody())
                    .build());
            if (isSuccess(status)) {
                return true;
            }
            registered.set(false);
            return false;
        } catch (Exception exception) {
            registered.set(false);
            LOG.warnv("Eureka heartbeat failed for {0}: {1}", serviceId, exception.getMessage());
            return false;
        }
    }

    private int send(HttpRequest request) throws Exception {
        return httpClient.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private URI appUri() {
        return URI.create(normalizedServerUrl() + "/apps/" + serviceId);
    }

    private URI instanceUri() {
        return URI.create(normalizedServerUrl() + "/apps/" + serviceId + "/" + effectiveInstanceHost() + ":" + instancePort);
    }

    private String normalizedServerUrl() {
        return eurekaServerUrl.endsWith("/")
                ? eurekaServerUrl.substring(0, eurekaServerUrl.length() - 1)
                : eurekaServerUrl;
    }

    private String resolveInstanceIpAddress(String host) {
        try {
            return InetAddress.getByName(host).getHostAddress();
        } catch (Exception exception) {
            return host;
        }
    }

    private String effectiveInstanceHost() {
        if (!"auto".equalsIgnoreCase(instanceHost.trim())) {
            return instanceHost;
        }
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.connect(new InetSocketAddress("8.8.8.8", 53));
            InetAddress localAddress = socket.getLocalAddress();
            if (!localAddress.isLoopbackAddress() && !localAddress.isAnyLocalAddress()) {
                return localAddress.getHostAddress();
            }
        } catch (Exception ignored) {
            // fallback to localhost
        }
        return "localhost";
    }

    private boolean isSuccess(int status) {
        return status >= 200 && status < 300;
    }
}
