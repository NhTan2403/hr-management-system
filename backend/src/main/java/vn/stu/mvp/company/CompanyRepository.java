package vn.stu.mvp.company;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CompanyRepository extends JpaRepository<Company, Long> {

    @Query("""
            select c from Company c
            where lower(c.name) like :kw escape '!' or lower(coalesce(c.address, '')) like :kw escape '!'""")
    Page<Company> search(@Param("kw") String keywordPattern, Pageable pageable);
}
