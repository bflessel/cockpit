package dev.cockpit.api;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/** Le verrou : les dépendances vont vers l'intérieur. */
@AnalyzeClasses(packages = "dev.cockpit.api", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    // Ajoute un domaine ici quand il est découplé : "calendar", "planning", "activity", "assistant".
    private static final String[] DONE = { "tasks" };

    private static String base(String domain) {
        return "dev.cockpit.api." + domain;
    }

    @ArchTest
    static void le_domaine_ne_connait_aucune_technique(JavaClasses classes) {
        for (String d : DONE) {
            noClasses().that().resideInAPackage(base(d) + ".domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                    "org.springframework..", "org.apache.kafka..", "jakarta..", "tools.jackson..",
                    base(d) + ".application..", base(d) + ".adapter..")
                .check(classes);
        }
    }

    @ArchTest
    static void l_application_ne_connait_ni_les_adaptateurs_ni_les_outils(JavaClasses classes) {
        for (String d : DONE) {
            noClasses().that().resideInAPackage(base(d) + ".application..")
                .should().dependOnClassesThat().resideInAnyPackage(
                    base(d) + ".adapter..",
                    "org.springframework.kafka..", "org.springframework.jdbc..", "org.springframework.web..")
                .check(classes);
        }
    }

    @ArchTest
    static void les_adaptateurs_d_entree_et_de_sortie_s_ignorent(JavaClasses classes) {
        for (String d : DONE) {
            noClasses().that().resideInAPackage(base(d) + ".adapter.in..")
                .should().dependOnClassesThat().resideInAPackage(base(d) + ".adapter.out..")
                .check(classes);
            noClasses().that().resideInAPackage(base(d) + ".adapter.out..")
                .should().dependOnClassesThat().resideInAPackage(base(d) + ".adapter.in..")
                .check(classes);
        }
    }
}
