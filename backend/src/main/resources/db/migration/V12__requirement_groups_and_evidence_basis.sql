-- Sprint 7 Final Quality: yalnızca EKLEME (V1-V11 değişmez). Eski analiz satırları NULL kalır (sessizce değiştirilmez).
-- alternative_group: ilandaki "A OR B" / "A and/or B" gereksinimlerinin ortak etiketi; aynı etikete sahip
--   gereksinimler puanlamada TEK birim sayılır (en iyi durum kazanır). NULL = bağımsız gereksinim.
-- evidence_basis: eşleşmenin kanıt türü (DIRECT = CV/proje/deneyim metni, SELF_RATED = yalnızca kullanıcının
--   girdiği yetkinlik seviyesi, RELATED = yalnızca ilişkili teknoloji, NONE = kanıt yok). NULL = eski analiz.
ALTER TABLE requirement
    ADD COLUMN alternative_group VARCHAR(40),
    ADD COLUMN evidence_basis    VARCHAR(20);
ALTER TABLE requirement
    ADD CONSTRAINT requirement_evidence_basis_check
        CHECK (evidence_basis IS NULL OR evidence_basis IN ('DIRECT', 'SELF_RATED', 'RELATED', 'NONE'));
