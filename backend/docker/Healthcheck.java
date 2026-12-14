import java.net.URI;
import java.net.http.*;
import java.time.Duration;
public class Healthcheck {public static void main(String[] args)throws Exception{var c=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();var r=c.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:8080/actuator/health/readiness")).timeout(Duration.ofSeconds(4)).build(),HttpResponse.BodyHandlers.discarding());if(r.statusCode()!=200)System.exit(1);}}
