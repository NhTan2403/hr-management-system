package vn.stu.mvp.company;

import java.time.Instant;

public record CompanyResponse(Long id, String name, String description, String address, String logo,
                              Instant createdAt, Instant updatedAt) {

    public static CompanyResponse from(Company c) {
        return new CompanyResponse(c.getId(), c.getName(), c.getDescription(), c.getAddress(), c.getLogo(),
                c.getCreatedAt(), c.getUpdatedAt());
    }
}
