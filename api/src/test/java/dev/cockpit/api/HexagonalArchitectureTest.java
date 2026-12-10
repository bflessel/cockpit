package dev.cockpit.api;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

import java.util.Arrays;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "dev.cockpit.api", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    private static final String[] DOMAINS = { "tasks", "calendar", "planning", "activity", "assistant" };
    private static final String SHARED = "dev.cockpit.api.shared..";
    private static final String LIVE = "dev.cockpit.api.live..";
    private static final String SECURITY = "dev.cockpit.api.security..";
    private static final String[] JSON_LIBRARIES = { "tools.jackson..", "com.fasterxml.jackson.." };

    private static String base(String domain) {
        return "dev.cockpit.api." + domain;
    }

    private static String[] concat(String[] first, String... second) {
        String[] all = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, all, first.length, second.length);
        return all;
    }

    @ArchTest
    static void domainKnowsNoFrameworkNorOuterLayer(JavaClasses classes) {
        for (String d : DOMAINS) {
            noClasses().that().resideInAPackage(base(d) + ".domain..")
                .should().dependOnClassesThat().resideInAnyPackage(concat(JSON_LIBRARIES,
                    "org.springframework..", "org.apache.kafka..", "jakarta..",
                    "dev.cockpit.api..application..", "dev.cockpit.api..adapter..", LIVE, SECURITY))
                .check(classes);
        }
    }

    @ArchTest
    static void applicationKnowsNeitherAdaptersNorTechnicalTools(JavaClasses classes) {
        for (String d : DOMAINS) {
            noClasses().that().resideInAPackage(base(d) + ".application..")
                .should().dependOnClassesThat().resideInAnyPackage(concat(JSON_LIBRARIES,
                    "dev.cockpit.api..adapter..",
                    "org.springframework.kafka..", "org.springframework.jdbc..", "org.springframework.web..",
                    "org.apache.kafka.."))
                .check(classes);
        }
    }

    @ArchTest
    static void applicationNotifiesBrowsersOnlyThroughTheChangeNotifierPort(JavaClasses classes) {
        for (String d : DOMAINS) {
            noClasses().that().resideInAPackage(base(d) + ".application..")
                .should().dependOnClassesThat().resideInAPackage(LIVE)
                .check(classes);
        }
    }

    @ArchTest
    static void inboundAndOutboundAdaptersIgnoreEachOther(JavaClasses classes) {
        for (String d : DOMAINS) {
            noClasses().that().resideInAPackage(base(d) + ".adapter.in..")
                .should().dependOnClassesThat().resideInAPackage(base(d) + ".adapter.out..")
                .check(classes);
            noClasses().that().resideInAPackage(base(d) + ".adapter.out..")
                .should().dependOnClassesThat().resideInAPackage(base(d) + ".adapter.in..")
                .check(classes);
        }
    }

    @ArchTest
    static void aDomainNeverReachesIntoAnotherDomainsAdapters(JavaClasses classes) {
        for (String d : DOMAINS) {
            for (String other : DOMAINS) {
                if (other.equals(d)) continue;
                noClasses().that().resideInAPackage(base(d) + "..")
                    .should().dependOnClassesThat().resideInAPackage(base(other) + ".adapter..")
                    .check(classes);
            }
        }
    }

    @ArchTest
    static void sharedTypesArePlainJava(JavaClasses classes) {
        noClasses().that().resideInAPackage(SHARED)
            .should().dependOnClassesThat().resideInAnyPackage(concat(JSON_LIBRARIES,
                "org.springframework..", "org.apache.kafka..", "jakarta..", "dev.cockpit.api..adapter.."))
            .check(classes);
    }
}
