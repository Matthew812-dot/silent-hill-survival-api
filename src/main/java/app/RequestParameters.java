package app;

final class RequestParameters {
    private RequestParameters() {}

    static int parseId(String value) {
        if (!value.matches("[0-9]+")) {
            throw new BadRequestException("Invalid ID");
        }

        int id;
        try {
            id = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Invalid ID", e);
        }
        if (id == 0) {
            throw new BadRequestException("Invalid ID");
        }
        return id;
    }
}
