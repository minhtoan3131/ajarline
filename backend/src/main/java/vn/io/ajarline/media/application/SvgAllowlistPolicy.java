package vn.io.ajarline.media.application;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.XMLConstants;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.parsers.SAXParserFactory;
import org.springframework.stereotype.Component;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;
import org.xml.sax.helpers.DefaultHandler;
import vn.io.ajarline.media.contract.MediaFailureCode;
import vn.io.ajarline.media.contract.MediaFieldError;
import vn.io.ajarline.media.contract.MediaOperationException;

/**
 * Checks an SVG file against an allowlist of elements and attributes.
 *
 * <p>A file that breaks the list is rejected with every problem named. The policy never
 * removes parts of the file. DOCTYPE and entities are refused by the parser itself.</p>
 */
@Component
public class SvgAllowlistPolicy {
    private static final String SVG_NAMESPACE = "http://www.w3.org/2000/svg";
    private static final int MAX_LISTED_VIOLATIONS = 20;
    private static final Set<String> ELEMENTS = Set.of(
            "svg", "g", "defs", "title", "desc", "path", "rect", "circle", "ellipse", "line",
            "polyline", "polygon", "linearGradient", "radialGradient", "stop", "clipPath",
            "mask", "pattern", "filter", "use");
    private static final Pattern URL_REFERENCE = Pattern.compile(
            "url\\(\\s*['\"]?([^)'\"]*)['\"]?\\s*\\)", Pattern.CASE_INSENSITIVE);

    /**
     * Reads the SVG and returns its size.
     *
     * @throws MediaOperationException with SVG_NOT_ALLOWED when the file breaks the allowlist,
     *         or IMAGE_UNREADABLE when it is not valid XML or has no usable viewBox
     */
    public SvgInfo inspect(InputStream input) {
        InspectionHandler handler = new InspectionHandler();
        try {
            SAXParserFactory factory = SAXParserFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setXIncludeAware(false);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.newSAXParser().parse(input, handler);
        } catch (SAXParseException exception) {
            if (exception.getMessage() != null && exception.getMessage().contains("DOCTYPE")) {
                throw notAllowed(List.of(new MediaFieldError(
                        "DOCTYPE", "DOCTYPE_NOT_ALLOWED", "DOCTYPE and entities are not allowed.")));
            }
            throw unreadable("The SVG file is not valid XML.");
        } catch (SAXException exception) {
            throw unreadable("The SVG file is not valid XML.");
        } catch (ParserConfigurationException exception) {
            throw new IllegalStateException("The XML parser cannot be configured.", exception);
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }

        if (!handler.violations.isEmpty()) {
            throw notAllowed(new ArrayList<>(handler.violations.values()));
        }
        return readViewBox(handler.viewBox);
    }

    private SvgInfo readViewBox(String viewBox) {
        if (viewBox == null) {
            throw unreadable("The SVG file needs a viewBox.");
        }
        String[] parts = viewBox.strip().split("[\\s,]+");
        if (parts.length != 4) {
            throw unreadable("The SVG viewBox is not valid.");
        }
        try {
            double width = Double.parseDouble(parts[2]);
            double height = Double.parseDouble(parts[3]);
            if (!(width > 0) || !(height > 0) || width > 1_000_000 || height > 1_000_000) {
                throw unreadable("The SVG viewBox is not valid.");
            }
            return new SvgInfo((int) Math.max(1, Math.round(width)), (int) Math.max(1, Math.round(height)));
        } catch (NumberFormatException exception) {
            throw unreadable("The SVG viewBox is not valid.");
        }
    }

    private MediaOperationException notAllowed(List<MediaFieldError> errors) {
        return new MediaOperationException(
                MediaFailureCode.SVG_NOT_ALLOWED, "The SVG file has parts that are not allowed.", errors);
    }

    private MediaOperationException unreadable(String message) {
        return new MediaOperationException(MediaFailureCode.IMAGE_UNREADABLE, message);
    }

    private static final class InspectionHandler extends DefaultHandler {
        private final Map<String, MediaFieldError> violations = new LinkedHashMap<>();
        private boolean rootSeen;
        private String viewBox;

        @Override
        public void startElement(String uri, String localName, String qName, Attributes attributes) {
            if (!rootSeen) {
                rootSeen = true;
                viewBox = attributes.getValue("viewBox");
            }
            if (!SVG_NAMESPACE.equals(uri) || !(ELEMENTS.contains(localName) || localName.startsWith("fe"))) {
                add(qName, "ELEMENT_NOT_ALLOWED", "The element " + qName + " is not allowed.");
            }
            for (int i = 0; i < attributes.getLength(); i++) {
                checkAttribute(localName, attributes.getLocalName(i), attributes.getQName(i), attributes.getValue(i));
            }
        }

        private void checkAttribute(String element, String name, String qName, String value) {
            String lower = name.toLowerCase(Locale.ROOT);
            if (lower.startsWith("on") || lower.equals("style")) {
                add(qName, "ATTRIBUTE_NOT_ALLOWED", "The attribute " + qName + " is not allowed.");
            }
            if (lower.equals("href") && !(element.equals("use") && value.startsWith("#"))) {
                add(qName, "REFERENCE_NOT_ALLOWED", "The attribute " + qName + " must point inside the file.");
            }
            Matcher matcher = URL_REFERENCE.matcher(value);
            while (matcher.find()) {
                if (!matcher.group(1).strip().startsWith("#")) {
                    add(qName, "REFERENCE_NOT_ALLOWED", "The attribute " + qName + " has a url() outside the file.");
                }
            }
        }

        private void add(String field, String code, String message) {
            if (violations.size() < MAX_LISTED_VIOLATIONS) {
                violations.putIfAbsent(code + ":" + field, new MediaFieldError(field, code, message));
            }
        }
    }
}
