package com.aifilm.api.response;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class ApiResponseTest {

    @Test
    void 성공_응답에_200과_SUCCESS_코드_및_성공_메시지와_데이터를_담는다() {
        ApiResponse<String> response = ApiResponse.success("data");

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(response.getCode()).isEqualTo("SUCCESS");
        assertThat(response.getMessage()).isEqualTo("요청에 성공했습니다.");
        assertThat(response.getData()).isEqualTo("data");
    }

    @Test
    void 실패_응답에_ErrorReason의_상태_코드_메시지를_담고_data는_null로_설정한다() {
        ApiResponse<Void> response = ApiResponse.fail(TestErrorCode.NOT_FOUND);

        assertThat(response.getStatus()).isEqualTo(404);
        assertThat(response.getCode()).isEqualTo("TEST_404_1");
        assertThat(response.getMessage()).isEqualTo("테스트 리소스를 찾을 수 없습니다.");
        assertThat(response.getData()).isNull();
        assertThat(response.getErrors()).isNull();
    }

    @Test
    void 필드_오류가_있으면_실패_응답의_errors에_담는다() {
        List<FieldErrorResponse> errors = List.of(new FieldErrorResponse("name", "필수 값입니다."));

        ApiResponse<Void> response = ApiResponse.fail(TestErrorCode.INVALID, errors);

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getCode()).isEqualTo("TEST_400_1");
        assertThat(response.getData()).isNull();
        assertThat(response.getErrors()).containsExactly(new FieldErrorResponse("name", "필수 값입니다."));
    }

}
