package com.cursocron.contract;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Architectural boundary contract test (Constitution Principle I & Domain Purity).
 *
 * <p>Statically inspects every Java source file under {@code com.cursocron.domain.**} to guarantee:
 * <ul>
 *   <li>Zero framework leakage ({@code org.springframework.*}, {@code jakarta.persistence.*},
 *       or outer-layer imports) inside the pure domain layer.</li>
 *   <li>Zero coupling between schedule/KPI engines ({@code domain.schedule.*}, {@code domain.kpi.*})
 *       and {@code PlanOrigin}.</li>
 * </ul>
 */
class DomainBoundaryTest {

    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*.*?\\*/", Pattern.DOTALL);
    private static final Pattern LINE_COMMENT = Pattern.compile("//.*");
    private static final Pattern FORBIDDEN_DOMAIN_IMPORT = Pattern.compile(
            "(?m)^\\s*import\\s+(?:static\\s+)?(org\\.springframework\\.|jakarta\\.persistence\\.|com\\.cursocron\\.(?:application|infrastructure|interfaces)\\.)"
    );
    private static final Pattern FORBIDDEN_QUALIFIED_FRAMEWORK_REF = Pattern.compile(
            "\\b(?:org\\.springframework|jakarta\\.persistence)\\.[A-Za-z0-9_.*]+"
    );
    private static final Pattern PLAN_ORIGIN_REFERENCE = Pattern.compile("\\bPlanOrigin\\b");

    @Test
    void domainLayerMustNotImportSpringOrJakartaPersistenceOrOuterLayers() throws IOException {
        Path domainRoot = resolveDomainRoot();
        List<Path> domainFiles = listJavaFiles(domainRoot);

        assertThat(domainFiles)
                .as("Expected pure domain Java source files under %s", domainRoot)
                .isNotEmpty();

        List<String> violations = new ArrayList<>();
        for (Path file : domainFiles) {
            String rawSource = Files.readString(file, StandardCharsets.UTF_8);
            String codeOnly = stripComments(rawSource);

            if (FORBIDDEN_DOMAIN_IMPORT.matcher(codeOnly).find()) {
                violations.add(relativePath(domainRoot, file) + " contains forbidden framework or outer-layer import");
            }
            if (FORBIDDEN_QUALIFIED_FRAMEWORK_REF.matcher(codeOnly).find()) {
                violations.add(relativePath(domainRoot, file) + " contains fully qualified Spring/JPA reference");
            }
        }

        assertThat(violations)
                .as("Pure domain classes must not depend on Spring, JPA, or outer layers")
                .isEmpty();
    }

    @Test
    void scheduleAndKpiEnginesMustNotReferencePlanOrigin() throws IOException {
        Path domainRoot = resolveDomainRoot();
        List<Path> targetPackages = List.of(
                domainRoot.resolve("schedule"),
                domainRoot.resolve("kpi")
        );

        List<Path> inspectedFiles = new ArrayList<>();
        List<String> violations = new ArrayList<>();

        for (Path pkgDir : targetPackages) {
            assertThat(Files.isDirectory(pkgDir))
                    .as("Expected package directory %s to exist", pkgDir)
                    .isTrue();

            List<Path> javaFiles = listJavaFiles(pkgDir);
            assertThat(javaFiles)
                    .as("Expected Java source files in %s", pkgDir)
                    .isNotEmpty();

            inspectedFiles.addAll(javaFiles);
            for (Path file : javaFiles) {
                String rawSource = Files.readString(file, StandardCharsets.UTF_8);
                String codeOnly = stripComments(rawSource);
                if (PLAN_ORIGIN_REFERENCE.matcher(codeOnly).find()) {
                    violations.add(relativePath(domainRoot, file) + " references PlanOrigin (violates Principle I)");
                }
            }
        }

        assertThat(inspectedFiles).isNotEmpty();
        assertThat(violations)
                .as("Schedule and KPI domain engines must remain completely agnostic to PlanOrigin (Principle I)")
                .isEmpty();
    }

    private static Path resolveDomainRoot() {
        Path direct = Path.of("src", "main", "java", "com", "cursocron", "domain");
        if (Files.isDirectory(direct)) {
            return direct.toAbsolutePath().normalize();
        }
        Path fromRepoRoot = Path.of("backend", "src", "main", "java", "com", "cursocron", "domain");
        if (Files.isDirectory(fromRepoRoot)) {
            return fromRepoRoot.toAbsolutePath().normalize();
        }
        throw new IllegalStateException("Unable to locate com.cursocron.domain source directory from " + Path.of("").toAbsolutePath());
    }

    private static List<Path> listJavaFiles(Path root) throws IOException {
        try (Stream<Path> stream = Files.walk(root)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(path -> path.toString().endsWith(".java"))
                    .sorted()
                    .toList();
        }
    }

    private static String stripComments(String source) {
        String withoutBlock = BLOCK_COMMENT.matcher(source).replaceAll("");
        return LINE_COMMENT.matcher(withoutBlock).replaceAll("");
    }

    private static String relativePath(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }
}

