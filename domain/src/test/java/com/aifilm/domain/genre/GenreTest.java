package com.aifilm.domain.genre;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class GenreTest {

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = " ")
    void 장르명이_누락되거나_공백이면_장르_생성에_실패한다(String blank) {
        assertThatThrownBy(() -> new Genre(blank, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

}
