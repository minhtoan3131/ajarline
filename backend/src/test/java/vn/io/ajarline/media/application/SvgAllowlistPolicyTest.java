package vn.io.ajarline.media.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaFieldError;
import vn.io.ajarline.media.contract.MediaOperationException;

class SvgAllowlistPolicyTest {

    private static final String OPEN = "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 120 80\">";

    private final SvgAllowlistPolicy policy = new SvgAllowlistPolicy();

    @ParameterizedTest(name = "[{index}] {0} passes")
    @ValueSource(strings = {"topic-ai", "topic-java", "topic-postgresql", "topic-spring-boot"})
    void inspect_ShouldAccept_WhenFileIsOneOfTheTopicPictures(String name) throws IOException {
        try (InputStream input = getClass().getResourceAsStream("/media/svg/" + name + ".svg")) {
            assertThat(input).isNotNull();

            SvgInfo info = policy.inspect(input);

            assertThat(info).isEqualTo(new SvgInfo(120, 120));
        }
    }

    @Test
    void inspect_ShouldReadSizeFromViewBox_WhenViewBoxUsesCommas() {
        SvgInfo info = inspect("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0,0,100,50\"><rect/></svg>");

        assertThat(info).isEqualTo(new SvgInfo(100, 50));
    }

    @Test
    void inspect_ShouldAccept_WhenUseAndUrlPointInsideTheFile() {
        SvgInfo info = inspect(OPEN + "<defs><linearGradient id=\"g\"/></defs>"
                + "<rect id=\"a\" fill=\"url(#g)\"/><use href=\"#a\"/></svg>");

        assertThat(info.width()).isEqualTo(120);
    }

    @ParameterizedTest(name = "[{index}] element {0} is refused")
    @ValueSource(strings = {"script", "foreignObject", "style", "image", "a", "animate", "set", "text"})
    void inspect_ShouldRejectFile_WhenElementIsNotAllowed(String element) {
        assertViolation(OPEN + "<" + element + "/></svg>", "ELEMENT_NOT_ALLOWED", element);
    }

    @Test
    void inspect_ShouldRejectFile_WhenElementIsOutsideTheSvgNamespace() {
        assertViolation(OPEN + "<x:rect xmlns:x=\"http://example.com/x\"/></svg>", "ELEMENT_NOT_ALLOWED", "x:rect");
    }

    @ParameterizedTest(name = "[{index}] attribute {0} is refused")
    @ValueSource(strings = {"onload", "onclick", "ONmouseover", "style"})
    void inspect_ShouldRejectFile_WhenAttributeIsNotAllowed(String attribute) {
        assertViolation(OPEN + "<rect " + attribute + "=\"x\"/></svg>", "ATTRIBUTE_NOT_ALLOWED", attribute);
    }

    @ParameterizedTest(name = "[{index}] {0}")
    @CsvSource(delimiter = '|', value = {
            "<use href=\"https://example.com/a.svg#x\"/>|href",
            "<use href=\"data:image/svg+xml;base64,AAAA\"/>|href",
            "<rect href=\"#a\"/>|href",
            "<rect fill=\"url(https://example.com/a)\"/>|fill",
            "<rect filter=\"url('http://example.com/f')\"/>|filter"})
    void inspect_ShouldRejectFile_WhenReferenceLeavesTheFile(String body, String field) {
        assertViolation(OPEN + body + "</svg>", "REFERENCE_NOT_ALLOWED", field);
    }

    @Test
    void inspect_ShouldRejectDoctype_WhenFileDeclaresEntities() {
        String xml = "<!DOCTYPE svg [<!ENTITY x \"y\">]>" + OPEN + "</svg>";

        assertViolation(xml, "DOCTYPE_NOT_ALLOWED", "DOCTYPE");
    }

    @Test
    void inspect_ShouldListEveryViolationOnce_WhenFileHasSeveral() {
        String xml = OPEN + "<script/><script/><rect onclick=\"a\"/><image/></svg>";

        assertThatThrownBy(() -> inspect(xml)).isInstanceOfSatisfying(MediaOperationException.class, failure ->
                assertThat(failure.errors()).extracting(MediaFieldError::field)
                        .containsExactly("script", "onclick", "image"));
    }

    @Test
    void inspect_ShouldReportUnreadable_WhenXmlIsBroken() {
        assertUnreadable(OPEN + "<rect></svg>");
    }

    @Test
    void inspect_ShouldReportUnreadable_WhenViewBoxIsMissingOrWrong() {
        assertUnreadable("<svg xmlns=\"http://www.w3.org/2000/svg\"/>");
        assertUnreadable("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 0 10\"/>");
        assertUnreadable("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"a b c d\"/>");
    }

    private SvgInfo inspect(String xml) {
        return policy.inspect(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
    }

    private void assertViolation(String xml, String code, String field) {
        assertThatThrownBy(() -> inspect(xml)).isInstanceOfSatisfying(MediaOperationException.class, failure -> {
            assertThat(failure.code()).isEqualTo(MediaFailureCode.SVG_NOT_ALLOWED);
            assertThat(failure.errors()).extracting(MediaFieldError::code, MediaFieldError::field)
                    .contains(org.assertj.core.groups.Tuple.tuple(code, field));
        });
    }

    private void assertUnreadable(String xml) {
        assertThatThrownBy(() -> inspect(xml)).isInstanceOfSatisfying(MediaOperationException.class,
                failure -> assertThat(failure.code()).isEqualTo(MediaFailureCode.IMAGE_UNREADABLE));
    }
}
