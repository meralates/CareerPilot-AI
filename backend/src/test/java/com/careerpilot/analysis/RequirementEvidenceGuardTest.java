package com.careerpilot.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RequirementEvidenceGuardTest {

    private static final String SNAPSHOT = """
            Master CV text:
            Built Java services with Spring Boot and RabbitMQ. Deployed with Docker.

            Technical Skills (self-rated, 0=Not Started .. 5=Expert):
            - Kafka [Messaging] — level 1/5
            - Kubernetes — level 4/5
            - Python — level 0/5

            """;

    private static Requirement req(String name, RequirementCategory cat, RequirementImportance imp, RequirementMatchStatus st) {
        Requirement r = new Requirement();
        r.setName(name);
        r.setRequirementText(name);
        r.setCategory(cat);
        r.setImportance(imp);
        r.setMatchStatus(st);
        r.setUserEvidence("ai says so");
        r.setWeight(imp == RequirementImportance.MANDATORY ? new BigDecimal("2.00") : BigDecimal.ONE);
        return r;
    }

    private static List<Requirement> run(String job, Double years, Requirement... reqs) {
        return RequirementEvidenceGuard.apply(new ArrayList<>(List.of(reqs)), new JobAnalysis(), SNAPSHOT, job, years, new ArrayList<>());
    }

    @Test
    void relatedTechnologyIsAtMostPartialAndSpringSecurityIsNotSpringBoot() {
        Requirement security = req("Spring Security", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        run("", 3.0, security);
        assertThat(security.getMatchStatus()).isEqualTo(RequirementMatchStatus.PARTIAL);
        assertThat(security.getEvidenceBasis()).isEqualTo(EvidenceBasis.RELATED);
        assertThat(security.getUserEvidence()).contains("Spring Boot");
    }

    @Test
    void directEvidenceStaysMetAndSelfRatedLevelIsSeparated() {
        Requirement docker = req("Docker", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        Requirement k8s = req("Kubernetes", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        Requirement kafka = req("Kafka", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        run("", 3.0, docker, k8s, kafka);
        assertThat(docker.getEvidenceBasis()).isEqualTo(EvidenceBasis.DIRECT);
        assertThat(docker.getMatchStatus()).isEqualTo(RequirementMatchStatus.MET);
        assertThat(k8s.getEvidenceBasis()).isEqualTo(EvidenceBasis.SELF_RATED);
        assertThat(k8s.getMatchStatus()).isEqualTo(RequirementMatchStatus.MET);       // level 4/5 is a credible self-rating
        assertThat(kafka.getEvidenceBasis()).isEqualTo(EvidenceBasis.SELF_RATED);
        assertThat(kafka.getMatchStatus()).isEqualTo(RequirementMatchStatus.PARTIAL); // level 1/5 only
    }

    @Test
    void aLevelZeroSkillIsNoEvidenceAtAll() {
        Requirement python = req("Python", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        run("", 3.0, python);
        assertThat(python.getMatchStatus()).isEqualTo(RequirementMatchStatus.MISSING);
        assertThat(python.getUserEvidence()).isNull();
    }

    @Test
    void unknownTechnologiesAreLeftToTheAi() {
        Requirement other = req("Hangfire", RequirementCategory.SKILL, RequirementImportance.PREFERRED, RequirementMatchStatus.MET);
        run("", 3.0, other);
        assertThat(other.getMatchStatus()).isEqualTo(RequirementMatchStatus.MET);
        assertThat(other.getEvidenceBasis()).isNull();
    }

    @Test
    void mandatoryYearsAreComparedWithRecordedProfessionalExperience() {
        Requirement years = req("7+ years of experience", RequirementCategory.EXPERIENCE, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        run("", 0.0, years);
        assertThat(years.getMatchStatus()).isEqualTo(RequirementMatchStatus.MISSING);

        Requirement mid = req("5 years of experience", RequirementCategory.EXPERIENCE, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        run("", 3.0, mid);
        assertThat(mid.getMatchStatus()).isEqualTo(RequirementMatchStatus.PARTIAL);

        Requirement ok = req("3 years of experience", RequirementCategory.EXPERIENCE, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        run("", 3.5, ok);
        assertThat(ok.getMatchStatus()).isEqualTo(RequirementMatchStatus.MET);
    }

    @Test
    void aMentionedButUnextractedTechnologyIsAddedAndAlternativeSiblingsJoinTheGroup() {
        Requirement docker = req("Docker", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        List<Requirement> out = run("Knowledge of Docker or Terraform and REST API design.", 3.0, docker);
        assertThat(out).extracting(Requirement::getName).contains("Terraform", "REST API");
        Requirement terraform = out.stream().filter(r -> r.getName().equals("Terraform")).findFirst().orElseThrow();
        assertThat(terraform.getAlternativeGroup()).isNotNull().isEqualTo(docker.getAlternativeGroup());
        Requirement rest = out.stream().filter(r -> r.getName().equals("REST API")).findFirst().orElseThrow();
        assertThat(rest.getAlternativeGroup()).isNull();
        assertThat(rest.getImportance()).isEqualTo(RequirementImportance.UNSPECIFIED);
    }

    @Test
    void alternativeGroupsCountAsOneUnitInTheScore() {
        Requirement docker = req("Docker", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MET);
        Requirement k8s = req("Kubernetes", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MISSING);
        docker.setAlternativeGroup("containers");
        k8s.setAlternativeGroup("containers");
        Requirement java = req("Java", RequirementCategory.SKILL, RequirementImportance.MANDATORY, RequirementMatchStatus.MISSING);
        ScoringResult result = TechnicalScoreCalculator.calculate(List.of(docker, k8s, java));
        assertThat(result.technicalScore()).isEqualByComparingTo("50.00"); // (2 + 0) / (2 + 2): Kubernetes is not a separate gap
        assertThat(result.coverageRate()).isEqualByComparingTo("100.00");
        assertThat(AlternativeGroups.covered(List.of(docker, k8s, java))).containsExactly(k8s);
    }
}
