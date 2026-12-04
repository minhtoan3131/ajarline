package vn.io.ajarline.platform.web;

/**
 * One entry of the errors list in a problem response.
 */
public record ApiFieldError(String field, String code, String message) {
}
