package com.aifilm;

import static org.assertj.core.api.Assertions.assertThat;

import com.aifilm.api.auth.token.AccessTokenIssuer;
import com.aifilm.domain.member.MemberRole;
import com.aifilm.support.IntegrationTest;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpResponse.BodyHandlers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.ObjectMapper;

// prod 프로파일에서 Nginx가 넘기는 X-Forwarded-* 헤더를 읽는지 확인한다.
// 클라이언트 IP정보를 처리하는 RemoteIpValve는 MockMvc가 아니라 실제 Tomcat에서만 동작하므로 실제 포트로 띄워 HTTP 요청을 보낸다.
@IntegrationTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("prod")
@Import(ForwardedHeadersTest.RequestInfoController.class)
class ForwardedHeadersTest {

    private static final String BEARER_PREFIX = "Bearer ";

    private final HttpClient httpClient = HttpClient.newHttpClient();

    @LocalServerPort
    private int port;

    @Autowired
    private AccessTokenIssuer accessTokenIssuer;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void X_Forwarded_헤더를_기반으로_원본_요청의_스킴과_클라이언트_IP를_복원한다() throws Exception {
        // given
        // 별도 Nginx 실행 없이 HttpClient로 리버스 프록시가 전달하는 요청을 재현한다.
        HttpRequest request = requestInfoRequestBuilder()
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-For", "203.0.113.10")
                .build();

        // when
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        RequestInfo requestInfo = objectMapper.readValue(response.body(), RequestInfo.class);

        // then
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(requestInfo.scheme()).isEqualTo("https");
        assertThat(requestInfo.clientIp()).isEqualTo("203.0.113.10");
    }

    @Test
    void X_Forwarded_헤더가_없으면_Tomcat에_직접_전달된_요청의_스킴과_출발지_IP를_사용한다() throws Exception {
        // given
        HttpRequest request = requestInfoRequestBuilder().build();

        // when
        HttpResponse<String> response = httpClient.send(request, BodyHandlers.ofString());
        RequestInfo requestInfo = objectMapper.readValue(response.body(), RequestInfo.class);

        // then
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(requestInfo.scheme()).isEqualTo("http");
        assertThat(requestInfo.clientIp()).isEqualTo("127.0.0.1");
    }

    private HttpRequest.Builder requestInfoRequestBuilder() {
        String accessToken = accessTokenIssuer.issue(1L, MemberRole.MEMBER);

        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/test/request-info"))
                .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + accessToken);
    }

    record RequestInfo(String scheme, String clientIp) {
    }

    // Tomcat이 해석한 요청 정보(스킴, 클라이언트IP)를 확인하기 위한 테스트용 컨트롤러
    @RestController
    static class RequestInfoController {

        @GetMapping("/test/request-info")
        RequestInfo requestInfo(HttpServletRequest request) {
            return new RequestInfo(request.getScheme(), request.getRemoteAddr());
        }
    }

}
