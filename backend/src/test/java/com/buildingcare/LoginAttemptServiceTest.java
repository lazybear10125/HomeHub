package com.buildingcare;

import com.buildingcare.exception.TooManyRequestsException;
import com.buildingcare.security.LoginAttemptService;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LoginAttemptServiceTest {

    @Test
    void successfulLoginClearsUserCounterButPreservesIpFailureCounter() {
        LoginAttemptService service = new LoginAttemptService();
        ReflectionTestUtils.setField(service, "maxUserFailures", 5);
        ReflectionTestUtils.setField(service, "maxIpFailures", 3);
        ReflectionTestUtils.setField(service, "lockSeconds", 300L);

        String ip = "192.168.1.55";
        // 2 failures from this IP against different usernames
        service.recordFailure("alice", ip);
        service.recordFailure("bob", ip);

        // Successful login by charlie from the same IP must NOT clear the IP counter
        service.recordSuccess("charlie", ip);
        assertThatCode(() -> service.checkAllowed("alice", ip)).doesNotThrowAnyException();

        // 1 more failure from the same IP hits maxIpFailures=3 and locks the IP
        service.recordFailure("dave", ip);
        assertThatThrownBy(() -> service.checkAllowed("anyone", ip))
                .isInstanceOf(TooManyRequestsException.class);
    }
}
