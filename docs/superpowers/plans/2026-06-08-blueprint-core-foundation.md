# Blueprint Core Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the first complete foundation slice: Gradle multi-module project, pure Java core/API/testkit, core blueprint model, transforms, graph resolution, validation reports, material summaries, placement-plan ordering, and `.fblueprint` ZIP manifest/partition storage tests.

**Architecture:** This slice creates `blueprint-core`, `blueprint-api`, `blueprint-testkit`, and a compiling `blueprint-neoforge` shell. Core and API stay free of Minecraft and NeoForge types. The NeoForge module is included only to prove the 1.21.1 ModDevGradle/JUnit/GameTest toolchain shape; commands, networking, vanilla adapters, and real world placement are separate implementation plans.

**Tech Stack:** Java 21, Gradle 8.14.3 wrapper, NeoForge 21.1.233, ModDevGradle 2.0.141, JUnit Jupiter 6.0.3, Jackson 2.21.3, NeoForge test framework.

---

## Sources Checked

- ModDevGradle plugin portal currently shows `net.neoforged.moddev` version `2.0.141`.
- NeoForge Maven release index lists the 1.21.1 line through `21.1.233`.
- Maven Central lists `org.junit.jupiter:junit-jupiter` stable release `6.0.3`.
- Maven Central lists `com.fasterxml.jackson.core:jackson-databind` release `2.21.3`.
- NeoForge ModDevGradle docs show the `neoForge` version assignment, run types including `gameTestServer`, JUnit `unitTest { enable(); testedMod = mods.blueprint }`, and `EphemeralTestServerProvider`.
- NeoForge Game Tests docs describe `/test`, `runGameTestServer`, and Game Test server behavior.

## Scope Boundary

This plan implements the first durable foundation. It does not implement vanilla capture, player commands, client projection rendering, network packets, world placement, inventory consumption, or GameTest fixtures beyond a toolchain smoke test. Those require the foundation types created here and should be planned separately.

## File Structure

Create this structure:

```text
settings.gradle
build.gradle
gradle.properties
.gitignore
blueprint-core/src/main/java/dev/blueprint/core/data/BlueprintData.java
blueprint-core/src/main/java/dev/blueprint/core/id/ResourceKey.java
blueprint-core/src/main/java/dev/blueprint/core/math/Direction.java
blueprint-core/src/main/java/dev/blueprint/core/math/Mirror.java
blueprint-core/src/main/java/dev/blueprint/core/math/Rotation.java
blueprint-core/src/main/java/dev/blueprint/core/math/Transform.java
blueprint-core/src/main/java/dev/blueprint/core/math/Vec3i.java
blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintDocument.java
blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintModule.java
blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintNode.java
blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintPort.java
blueprint-core/src/main/java/dev/blueprint/core/model/ModuleInstance.java
blueprint-core/src/main/java/dev/blueprint/core/model/PlacementStrategy.java
blueprint-core/src/test/java/dev/blueprint/core/model/BlueprintModelTest.java
blueprint-core/src/main/java/dev/blueprint/core/graph/GraphResolver.java
blueprint-core/src/main/java/dev/blueprint/core/graph/ResolvedBlueprintGraph.java
blueprint-core/src/main/java/dev/blueprint/core/validation/Diagnostic.java
blueprint-core/src/main/java/dev/blueprint/core/validation/DiagnosticSeverity.java
blueprint-core/src/main/java/dev/blueprint/core/validation/ValidationReport.java
blueprint-core/src/main/java/dev/blueprint/core/validation/BlueprintValidator.java
blueprint-core/src/main/java/dev/blueprint/core/material/MaterialRequirement.java
blueprint-core/src/main/java/dev/blueprint/core/material/MaterialReport.java
blueprint-core/src/main/java/dev/blueprint/core/placement/PlacementPlan.java
blueprint-core/src/main/java/dev/blueprint/core/placement/PlacementPlanner.java
blueprint-core/src/main/java/dev/blueprint/core/placement/PlacementStep.java
blueprint-core/src/main/java/dev/blueprint/core/storage/BlueprintStorage.java
blueprint-core/src/main/java/dev/blueprint/core/storage/BlueprintManifest.java
blueprint-core/src/test/java/dev/blueprint/core/data/BlueprintDataTest.java
blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java
blueprint-core/src/test/java/dev/blueprint/core/graph/GraphResolverTest.java
blueprint-core/src/test/java/dev/blueprint/core/validation/BlueprintValidatorTest.java
blueprint-core/src/test/java/dev/blueprint/core/material/MaterialReportTest.java
blueprint-core/src/test/java/dev/blueprint/core/placement/PlacementPlannerTest.java
blueprint-core/src/test/java/dev/blueprint/core/storage/BlueprintStorageTest.java
blueprint-api/src/main/java/dev/blueprint/api/adapter/CaptureAdapter.java
blueprint-api/src/main/java/dev/blueprint/api/adapter/PlacementAdapter.java
blueprint-api/src/main/java/dev/blueprint/api/adapter/PreviewAdapter.java
blueprint-api/src/main/java/dev/blueprint/api/material/MaterialResolver.java
blueprint-api/src/main/java/dev/blueprint/api/policy/PlacementPolicy.java
blueprint-api/src/main/java/dev/blueprint/api/schema/NodeSchema.java
blueprint-testkit/src/main/java/dev/blueprint/testkit/BlueprintFixtures.java
blueprint-testkit/src/test/java/dev/blueprint/testkit/BlueprintFixturesTest.java
blueprint-neoforge/src/main/java/dev/blueprint/neoforge/BlueprintMod.java
blueprint-neoforge/src/main/resources/META-INF/neoforge.mods.toml
blueprint-neoforge/src/test/java/dev/blueprint/neoforge/NeoForgeUnitSmokeTest.java
```

## Task 1: Gradle Workspace And Toolchain

**Files:**
- Create: `settings.gradle`
- Create: `build.gradle`
- Create: `gradle.properties`
- Create: `.gitignore`
- Create: `blueprint-neoforge/src/main/resources/META-INF/neoforge.mods.toml`

- [ ] **Step 1: Write the workspace files**

Create `settings.gradle`:

```groovy
pluginManagement {
    repositories {
        gradlePluginPortal()
        maven {
            name = "NeoForged"
            url = uri("https://maven.neoforged.net/releases")
        }
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
        maven {
            name = "NeoForged"
            url = uri("https://maven.neoforged.net/releases")
        }
    }
}

rootProject.name = "blueprint"

include "blueprint-core"
include "blueprint-api"
include "blueprint-testkit"
include "blueprint-neoforge"
```

Create `gradle.properties`:

```properties
org.gradle.jvmargs=-Xmx3G
org.gradle.parallel=true
org.gradle.caching=true
java_version=21
mod_id=blueprint
mod_name=Blueprint
mod_group_id=dev.vfyjxf.skyprint
mod_version=0.1.0
neoforge_version=21.1.233
junit_version=6.0.3
jackson_version=2.21.3
```

Create `.gitignore`:

```gitignore
.gradle/
build/
out/
run/
runs/
*.ipr
*.iws
*.iml
.idea/
```

Create `build.gradle`:

```groovy
plugins {
    id "net.neoforged.moddev" version "2.0.141" apply false
}

allprojects {
    group = providers.gradleProperty("mod_group_id").get()
    version = providers.gradleProperty("mod_version").get()
}

subprojects {
    apply plugin: "java-library"

    java {
        toolchain {
            languageVersion = JavaLanguageVersion.of(providers.gradleProperty("java_version").get().toInteger())
        }
        withSourcesJar()
    }

    tasks.withType(JavaCompile).configureEach {
        options.encoding = "UTF-8"
        options.release = providers.gradleProperty("java_version").get().toInteger()
    }

    dependencies {
        testImplementation "org.junit.jupiter:junit-jupiter:${providers.gradleProperty("junit_version").get()}"
        testRuntimeOnly "org.junit.platform:junit-platform-launcher"
    }

    test {
        useJUnitPlatform()
    }
}

project(":blueprint-core") {
    dependencies {
        api "com.fasterxml.jackson.core:jackson-databind:${providers.gradleProperty("jackson_version").get()}"
        api "com.fasterxml.jackson.core:jackson-core:${providers.gradleProperty("jackson_version").get()}"
    }
}

project(":blueprint-api") {
    dependencies {
        api project(":blueprint-core")
    }
}

project(":blueprint-testkit") {
    dependencies {
        api project(":blueprint-core")
        testImplementation project(":blueprint-api")
    }
}

project(":blueprint-neoforge") {
    apply plugin: "net.neoforged.moddev"

    dependencies {
        implementation project(":blueprint-core")
        implementation project(":blueprint-api")
        testImplementation "net.neoforged:testframework:${providers.gradleProperty("neoforge_version").get()}"
    }

    neoForge {
        version = providers.gradleProperty("neoforge_version").get()
        validateAccessTransformers = true

        runs {
            client {
                client()
                gameDirectory = project.file("runs/client")
            }
            server {
                server()
                gameDirectory = project.file("runs/server")
            }
            gameTestServer {
                type = "gameTestServer"
                gameDirectory = project.file("runs/gameTestServer")
            }
        }

        mods {
            blueprint {
                sourceSet sourceSets.main
            }
        }

        unitTest {
            enable()
            testedMod = mods.blueprint
        }
    }
}
```

Create `blueprint-neoforge/src/main/resources/META-INF/neoforge.mods.toml`:

```toml
modLoader = "javafml"
loaderVersion = "[4,)"
license = "MIT"

[[mods]]
modId = "blueprint"
version = "${file.jarVersion}"
displayName = "Blueprint"
description = "Factory-style blueprint capture, validation, planning, and placement foundation."
authors = "Blueprint contributors"

[[dependencies.blueprint]]
modId = "neoforge"
type = "required"
versionRange = "[21.1,)"
ordering = "NONE"
side = "BOTH"

[[dependencies.blueprint]]
modId = "minecraft"
type = "required"
versionRange = "[1.21.1,1.21.2)"
ordering = "NONE"
side = "BOTH"
```

- [ ] **Step 2: Generate Gradle wrapper**

Run:

```bash
gradle wrapper --gradle-version 8.14.3 --distribution-type bin
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 3: Verify projects resolve**

Run:

```bash
./gradlew projects
```

Expected: output lists `:blueprint-core`, `:blueprint-api`, `:blueprint-testkit`, and `:blueprint-neoforge`, ending with `BUILD SUCCESSFUL`.

- [ ] **Step 4: Commit**

```bash
git add .gitignore settings.gradle build.gradle gradle.properties gradlew gradlew.bat gradle/wrapper blueprint-neoforge/src/main/resources/META-INF/neoforge.mods.toml
git commit -m "build: add blueprint multi-module workspace"
```

## Task 2: Platform-Neutral Data And Identifiers

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/data/BlueprintDataTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/data/BlueprintData.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/id/ResourceKey.java`

- [ ] **Step 1: Write failing tests**

Create `blueprint-core/src/test/java/dev/blueprint/core/data/BlueprintDataTest.java`:

```java
package dev.vfyjxf.skyprint.core.data;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlueprintDataTest {
    @Test
    void createsStableObjectData() {
        BlueprintData data = BlueprintData.object(Map.of(
                "id", BlueprintData.string("minecraft:oak_planks"),
                "waterlogged", BlueprintData.bool(false),
                "delay", BlueprintData.integer(2)
        ));

        assertEquals("minecraft:oak_planks", data.required("id").asText());
        assertEquals(false, data.required("waterlogged").asBoolean());
        assertEquals(2, data.required("delay").asInt());
        assertTrue(data.toJson().contains("oak_planks"));
    }

    @Test
    void rejectsInvalidResourceKeys() {
        assertEquals("minecraft:stone", ResourceKey.parse("minecraft:stone").toString());
        assertThrows(IllegalArgumentException.class, () -> ResourceKey.parse("MissingNamespace"));
        assertThrows(IllegalArgumentException.class, () -> ResourceKey.parse("minecraft:"));
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.data.BlueprintDataTest
```

Expected: FAIL because `BlueprintData` and `ResourceKey` do not exist.

- [ ] **Step 3: Implement data wrapper and resource key**

Create `blueprint-core/src/main/java/dev/blueprint/core/id/ResourceKey.java`:

```java
package dev.vfyjxf.skyprint.core.id;

import java.util.Objects;
import java.util.regex.Pattern;

public record ResourceKey(String namespace, String path) {
    private static final Pattern NAMESPACE = Pattern.compile("[a-z0-9_.-]+");
    private static final Pattern PATH = Pattern.compile("[a-z0-9_./-]+");

    public ResourceKey {
        Objects.requireNonNull(namespace, "namespace");
        Objects.requireNonNull(path, "path");
        if (!NAMESPACE.matcher(namespace).matches()) {
            throw new IllegalArgumentException("Invalid namespace: " + namespace);
        }
        if (!PATH.matcher(path).matches()) {
            throw new IllegalArgumentException("Invalid path: " + path);
        }
    }

    public static ResourceKey parse(String value) {
        Objects.requireNonNull(value, "value");
        int separator = value.indexOf(':');
        if (separator <= 0 || separator == value.length() - 1) {
            throw new IllegalArgumentException("Resource key must be namespace:path: " + value);
        }
        return new ResourceKey(value.substring(0, separator), value.substring(separator + 1));
    }

    @Override
    public String toString() {
        return namespace + ":" + path;
    }
}
```

Create `blueprint-core/src/main/java/dev/blueprint/core/data/BlueprintData.java`:

```java
package dev.vfyjxf.skyprint.core.data;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.Objects;

public record BlueprintData(JsonNode node) {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    public BlueprintData {
        node = Objects.requireNonNull(node, "node").deepCopy();
    }

    public static BlueprintData emptyObject() {
        return new BlueprintData(JsonNodeFactory.instance.objectNode());
    }

    public static BlueprintData string(String value) {
        return new BlueprintData(JsonNodeFactory.instance.textNode(value));
    }

    public static BlueprintData bool(boolean value) {
        return new BlueprintData(JsonNodeFactory.instance.booleanNode(value));
    }

    public static BlueprintData integer(int value) {
        return new BlueprintData(JsonNodeFactory.instance.numberNode(value));
    }

    public static BlueprintData object(Map<String, BlueprintData> values) {
        ObjectNode object = JsonNodeFactory.instance.objectNode();
        values.forEach((key, value) -> object.set(key, value.node()));
        return new BlueprintData(object);
    }

    public BlueprintData required(String field) {
        JsonNode child = node.get(field);
        if (child == null) {
            throw new IllegalArgumentException("Missing blueprint data field: " + field);
        }
        return new BlueprintData(child);
    }

    public String asText() {
        return node.asText();
    }

    public boolean asBoolean() {
        return node.asBoolean();
    }

    public int asInt() {
        return node.asInt();
    }

    public String toJson() {
        try {
            return MAPPER.writeValueAsString(node);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Failed to encode blueprint data", exception);
        }
    }
}
```

- [ ] **Step 4: Run tests to verify pass**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.data.BlueprintDataTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/data/BlueprintData.java blueprint-core/src/main/java/dev/blueprint/core/id/ResourceKey.java blueprint-core/src/test/java/dev/blueprint/core/data/BlueprintDataTest.java
git commit -m "feat(core): add platform-neutral data primitives"
```

## Task 3: Geometry And Transforms

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/math/Direction.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/math/Mirror.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/math/Rotation.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/math/Transform.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/math/Vec3i.java`

- [ ] **Step 1: Write failing tests**

Create `blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java`:

```java
package dev.vfyjxf.skyprint.core.math;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class TransformTest {
    @Test
    void rotatesAndTranslatesAroundModuleOrigin() {
        Transform transform = new Transform(new Vec3i(10, 2, -3), Rotation.CLOCKWISE_90, Mirror.NONE);

        assertEquals(new Vec3i(8, 6, -2), transform.apply(new Vec3i(1, 4, 2)));
        assertEquals(Direction.EAST, transform.apply(Direction.SOUTH));
    }

    @Test
    void mirrorsBeforeRotation() {
        Transform transform = new Transform(new Vec3i(0, 0, 0), Rotation.CLOCKWISE_180, Mirror.FRONT_BACK);

        assertEquals(new Vec3i(-2, 0, 1), transform.apply(new Vec3i(2, 0, 1)));
        assertEquals(Direction.NORTH, transform.apply(Direction.SOUTH));
    }

    @Test
    void composesTransformsInApplicationOrder() {
        Transform parent = new Transform(new Vec3i(10, 0, 0), Rotation.CLOCKWISE_90, Mirror.NONE);
        Transform child = new Transform(new Vec3i(0, 0, 5), Rotation.NONE, Mirror.NONE);

        Transform combined = parent.then(child);

        assertEquals(parent.apply(child.apply(new Vec3i(1, 0, 2))), combined.apply(new Vec3i(1, 0, 2)));
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.math.TransformTest
```

Expected: FAIL because math types do not exist.

- [ ] **Step 3: Implement geometry**

Create `blueprint-core/src/main/java/dev/blueprint/core/math/Vec3i.java`:

```java
package dev.vfyjxf.skyprint.core.math;

public record Vec3i(int x, int y, int z) {
    public Vec3i add(Vec3i other) {
        return new Vec3i(x + other.x, y + other.y, z + other.z);
    }
}
```

Create `blueprint-core/src/main/java/dev/blueprint/core/math/Direction.java`:

```java
package dev.vfyjxf.skyprint.core.math;

public enum Direction {
    NORTH,
    EAST,
    SOUTH,
    WEST,
    UP,
    DOWN
}
```

Create `blueprint-core/src/main/java/dev/blueprint/core/math/Rotation.java`:

```java
package dev.vfyjxf.skyprint.core.math;

public enum Rotation {
    NONE,
    CLOCKWISE_90,
    CLOCKWISE_180,
    COUNTERCLOCKWISE_90;

    public Vec3i apply(Vec3i position) {
        return switch (this) {
            case NONE -> position;
            case CLOCKWISE_90 -> new Vec3i(-position.z(), position.y(), position.x());
            case CLOCKWISE_180 -> new Vec3i(-position.x(), position.y(), -position.z());
            case COUNTERCLOCKWISE_90 -> new Vec3i(position.z(), position.y(), -position.x());
        };
    }

    public Direction apply(Direction direction) {
        if (direction == Direction.UP || direction == Direction.DOWN) {
            return direction;
        }
        return switch (this) {
            case NONE -> direction;
            case CLOCKWISE_90 -> switch (direction) {
                case NORTH -> Direction.EAST;
                case EAST -> Direction.SOUTH;
                case SOUTH -> Direction.WEST;
                case WEST -> Direction.NORTH;
                default -> direction;
            };
            case CLOCKWISE_180 -> switch (direction) {
                case NORTH -> Direction.SOUTH;
                case EAST -> Direction.WEST;
                case SOUTH -> Direction.NORTH;
                case WEST -> Direction.EAST;
                default -> direction;
            };
            case COUNTERCLOCKWISE_90 -> switch (direction) {
                case NORTH -> Direction.WEST;
                case EAST -> Direction.NORTH;
                case SOUTH -> Direction.EAST;
                case WEST -> Direction.SOUTH;
                default -> direction;
            };
        };
    }

}
```

Create `blueprint-core/src/main/java/dev/blueprint/core/math/Mirror.java`:

```java
package dev.vfyjxf.skyprint.core.math;

public enum Mirror {
    NONE,
    LEFT_RIGHT,
    FRONT_BACK;

    public Vec3i apply(Vec3i position) {
        return switch (this) {
            case NONE -> position;
            case LEFT_RIGHT -> new Vec3i(-position.x(), position.y(), position.z());
            case FRONT_BACK -> new Vec3i(position.x(), position.y(), -position.z());
        };
    }

    public Direction apply(Direction direction) {
        return switch (this) {
            case NONE -> direction;
            case LEFT_RIGHT -> switch (direction) {
                case EAST -> Direction.WEST;
                case WEST -> Direction.EAST;
                default -> direction;
            };
            case FRONT_BACK -> switch (direction) {
                case NORTH -> Direction.SOUTH;
                case SOUTH -> Direction.NORTH;
                default -> direction;
            };
        };
    }

}
```

Create `blueprint-core/src/main/java/dev/blueprint/core/math/Transform.java`:

```java
package dev.vfyjxf.skyprint.core.math;

import java.util.Objects;

public record Transform(Vec3i translation, Rotation rotation, Mirror mirror) {
    public static final Transform IDENTITY = new Transform(new Vec3i(0, 0, 0), Rotation.NONE, Mirror.NONE);

    public Transform {
        Objects.requireNonNull(translation, "translation");
        Objects.requireNonNull(rotation, "rotation");
        Objects.requireNonNull(mirror, "mirror");
    }

    public Vec3i apply(Vec3i position) {
        return rotation.apply(mirror.apply(position)).add(translation);
    }

    public Direction apply(Direction direction) {
        return rotation.apply(mirror.apply(direction));
    }

    public Transform then(Transform child) {
        Objects.requireNonNull(child, "child");
        Vec3i combinedTranslation = apply(child.translation());
        Vec3i xAxis = apply(child.apply(new Vec3i(1, 0, 0))).add(new Vec3i(-combinedTranslation.x(), -combinedTranslation.y(), -combinedTranslation.z()));
        Vec3i zAxis = apply(child.apply(new Vec3i(0, 0, 1))).add(new Vec3i(-combinedTranslation.x(), -combinedTranslation.y(), -combinedTranslation.z()));
        for (Mirror candidateMirror : Mirror.values()) {
            for (Rotation candidateRotation : Rotation.values()) {
                Transform candidate = new Transform(combinedTranslation, candidateRotation, candidateMirror);
                if (candidate.apply(new Vec3i(1, 0, 0)).add(new Vec3i(-combinedTranslation.x(), -combinedTranslation.y(), -combinedTranslation.z())).equals(xAxis)
                        && candidate.apply(new Vec3i(0, 0, 1)).add(new Vec3i(-combinedTranslation.x(), -combinedTranslation.y(), -combinedTranslation.z())).equals(zAxis)) {
                    return candidate;
                }
            }
        }
        throw new IllegalStateException("Unable to compose blueprint transforms");
    }
}
```

- [ ] **Step 4: Run tests to verify pass**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.math.TransformTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/math blueprint-core/src/test/java/dev/blueprint/core/math/TransformTest.java
git commit -m "feat(core): add blueprint transforms"
```

## Task 4: Core Model Records

**Files:**
- Create: `blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintDocument.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintModule.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintNode.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/model/BlueprintPort.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/model/ModuleInstance.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/model/PlacementStrategy.java`
- Create: `blueprint-core/src/test/java/dev/blueprint/core/model/BlueprintModelTest.java`

- [ ] **Step 1: Write failing model tests**

Create `BlueprintModelTest.java`:

```java
package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

final class BlueprintModelTest {
    @Test
    void nodeDefaultsToStrictPlacement() {
        BlueprintNode node = new BlueprintNode(
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.IDENTITY,
                BlueprintData.emptyObject(),
                Set.of(),
                null,
                List.of()
        );

        assertEquals(PlacementStrategy.REQUIRE_EMPTY, node.placementStrategy());
    }

    @Test
    void documentFindsModuleById() {
        BlueprintModule root = new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:line"),
                "Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of()
        );

        assertEquals(root, document.module("root"));
        assertThrows(IllegalArgumentException.class, () -> document.module("missing"));
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.model.BlueprintModelTest
```

Expected: FAIL because model classes do not exist.

- [ ] **Step 3: Add model classes**

Create `PlacementStrategy.java`:

```java
package dev.vfyjxf.skyprint.core.model;

public enum PlacementStrategy {
    REQUIRE_EMPTY,
    MATCH_OR_PLACE,
    REPLACE_SOFT,
    IGNORE_EXISTING,
    ADAPTER_DEFINED
}
```

Create `BlueprintNode.java`:

```java
package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public record BlueprintNode(
        String id,
        ResourceKey nodeType,
        Vec3i position,
        Transform localTransform,
        BlueprintData config,
        Set<String> tags,
        PlacementStrategy placementStrategy,
        List<String> dependsOn
) {
    public BlueprintNode {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Node id must not be blank");
        }
        Objects.requireNonNull(nodeType, "nodeType");
        Objects.requireNonNull(position, "position");
        localTransform = localTransform == null ? Transform.IDENTITY : localTransform;
        config = config == null ? BlueprintData.emptyObject() : config;
        tags = Set.copyOf(tags == null ? Set.of() : tags);
        placementStrategy = placementStrategy == null ? PlacementStrategy.REQUIRE_EMPTY : placementStrategy;
        dependsOn = List.copyOf(dependsOn == null ? List.of() : dependsOn);
    }
}
```

Create `BlueprintPort.java`:

```java
package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Direction;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;
import java.util.Set;

public record BlueprintPort(
        String id,
        ResourceKey type,
        Vec3i position,
        Direction direction,
        Set<String> tags,
        BlueprintData config
) {
    public BlueprintPort {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Port id must not be blank");
        }
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(direction, "direction");
        tags = Set.copyOf(tags == null ? Set.of() : tags);
        config = config == null ? BlueprintData.emptyObject() : config;
    }
}
```

Create `ModuleInstance.java`:

```java
package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.math.Transform;

import java.util.Map;
import java.util.Objects;

public record ModuleInstance(
        String id,
        String moduleId,
        Transform transform,
        Map<String, BlueprintData> parameterBindings,
        Map<String, String> portConnections
) {
    public ModuleInstance {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Module instance id must not be blank");
        }
        if (moduleId == null || moduleId.isBlank()) {
            throw new IllegalArgumentException("Referenced module id must not be blank");
        }
        transform = Objects.requireNonNullElse(transform, Transform.IDENTITY);
        parameterBindings = Map.copyOf(parameterBindings == null ? Map.of() : parameterBindings);
        portConnections = Map.copyOf(portConnections == null ? Map.of() : portConnections);
    }
}
```

Create `BlueprintModule.java`:

```java
package dev.vfyjxf.skyprint.core.model;

import java.util.List;
import java.util.Map;

public record BlueprintModule(
        String id,
        String name,
        List<BlueprintNode> nodes,
        List<BlueprintPort> ports,
        List<ModuleInstance> instances,
        Map<String, String> parameters
) {
    public BlueprintModule {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Module id must not be blank");
        }
        name = name == null || name.isBlank() ? id : name;
        nodes = List.copyOf(nodes == null ? List.of() : nodes);
        ports = List.copyOf(ports == null ? List.of() : ports);
        instances = List.copyOf(instances == null ? List.of() : instances);
        parameters = Map.copyOf(parameters == null ? Map.of() : parameters);
    }
}
```

Create `BlueprintDocument.java`:

```java
package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.List;
import java.util.Map;

public record BlueprintDocument(
        ResourceKey id,
        String name,
        String formatVersion,
        String createdMinecraftVersion,
        String createdModVersion,
        List<BlueprintModule> modules,
        Map<String, String> adapterVersions
) {
    public BlueprintDocument {
        if (id == null) {
            throw new IllegalArgumentException("Document id must not be null");
        }
        name = name == null || name.isBlank() ? id.toString() : name;
        formatVersion = formatVersion == null || formatVersion.isBlank() ? "1" : formatVersion;
        createdMinecraftVersion = createdMinecraftVersion == null ? "unknown" : createdMinecraftVersion;
        createdModVersion = createdModVersion == null ? "unknown" : createdModVersion;
        modules = List.copyOf(modules == null ? List.of() : modules);
        adapterVersions = Map.copyOf(adapterVersions == null ? Map.of() : adapterVersions);
    }

    public BlueprintModule module(String moduleId) {
        return modules.stream()
                .filter(module -> module.id().equals(moduleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown module: " + moduleId));
    }
}
```

- [ ] **Step 4: Run model tests**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.model.BlueprintModelTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/model blueprint-core/src/test/java/dev/blueprint/core/model/BlueprintModelTest.java
git commit -m "feat(core): add blueprint document model"
```

## Task 5: Module Graph Resolution

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/graph/GraphResolverTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/graph/GraphResolver.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/graph/ResolvedBlueprintGraph.java`

- [ ] **Step 1: Write failing graph test**

Create `GraphResolverTest.java`:

```java
package dev.vfyjxf.skyprint.core.graph;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class GraphResolverTest {
    @Test
    void resolvesNestedModuleNodesWithAccumulatedTransforms() {
        BlueprintNode gearbox = new BlueprintNode(
                "gearbox",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(1, 0, 2),
                Transform.IDENTITY,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.REQUIRE_EMPTY,
                List.of()
        );
        BlueprintModule leaf = new BlueprintModule("leaf", "Leaf", List.of(gearbox), List.of(), List.of(), Map.of());
        BlueprintModule segment = new BlueprintModule(
                "segment",
                "Segment",
                List.of(),
                List.of(),
                List.of(new ModuleInstance(
                        "segment-1",
                        "leaf",
                        new Transform(new Vec3i(0, 0, 5), Rotation.NONE, Mirror.NONE),
                        Map.of(),
                        Map.of()
                )),
                Map.of()
        );
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance(
                        "line-a",
                        "segment",
                        new Transform(new Vec3i(10, 0, 0), Rotation.CLOCKWISE_90, Mirror.NONE),
                        Map.of(),
                        Map.of()
                )),
                Map.of()
        );
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root, segment, leaf),
                Map.of()
        );

        ResolvedBlueprintGraph graph = new GraphResolver().resolve(document, "root");

        assertEquals(1, graph.nodes().size());
        assertEquals("line-a/segment-1/gearbox", graph.nodes().getFirst().id());
        assertEquals(new Vec3i(3, 0, 1), graph.nodes().getFirst().position());
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.graph.GraphResolverTest
```

Expected: FAIL because graph classes do not exist.

- [ ] **Step 3: Implement graph resolver**

Create `ResolvedBlueprintGraph.java`:

```java
package dev.vfyjxf.skyprint.core.graph;

import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;

import java.util.List;

public record ResolvedBlueprintGraph(String rootModuleId, List<BlueprintNode> nodes, List<BlueprintPort> ports) {
    public ResolvedBlueprintGraph {
        nodes = List.copyOf(nodes);
        ports = List.copyOf(ports);
    }
}
```

Create `GraphResolver.java`:

```java
package dev.vfyjxf.skyprint.core.graph;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class GraphResolver {
    public ResolvedBlueprintGraph resolve(BlueprintDocument document, String rootModuleId) {
        List<BlueprintNode> nodes = new ArrayList<>();
        List<BlueprintPort> ports = new ArrayList<>();
        expand(document, document.module(rootModuleId), "", Transform.IDENTITY, nodes, ports, new HashSet<>());
        return new ResolvedBlueprintGraph(rootModuleId, nodes, ports);
    }

    private void expand(
            BlueprintDocument document,
            BlueprintModule module,
            String prefix,
            Transform accumulatedTransform,
            List<BlueprintNode> nodes,
            List<BlueprintPort> ports,
            Set<String> stack
    ) {
        if (!stack.add(module.id())) {
            throw new IllegalArgumentException("Cyclic module reference involving " + module.id());
        }
        for (BlueprintNode node : module.nodes()) {
            nodes.add(new BlueprintNode(
                    prefix + node.id(),
                    node.nodeType(),
                    accumulatedTransform.apply(node.position()),
                    node.localTransform(),
                    node.config(),
                    node.tags(),
                    node.placementStrategy(),
                    node.dependsOn()
            ));
        }
        ports.addAll(module.ports());
        for (ModuleInstance instance : module.instances()) {
            BlueprintModule child = document.module(instance.moduleId());
            expand(
                    document,
                    child,
                    prefix + instance.id() + "/",
                    accumulatedTransform.then(instance.transform()),
                    nodes,
                    ports,
                    stack
            );
        }
        stack.remove(module.id());
    }
}
```

- [ ] **Step 4: Run graph test**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.graph.GraphResolverTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/graph blueprint-core/src/test/java/dev/blueprint/core/graph/GraphResolverTest.java
git commit -m "feat(core): resolve module graphs"
```

## Task 6: Validation Reports And Structural Validator

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/validation/BlueprintValidatorTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/validation/Diagnostic.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/validation/DiagnosticSeverity.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/validation/ValidationReport.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/validation/BlueprintValidator.java`

- [ ] **Step 1: Write failing validation tests**

Create `BlueprintValidatorTest.java`:

```java
package dev.vfyjxf.skyprint.core.validation;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlueprintValidatorTest {
    @Test
    void reportsMissingReferencedModule() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance("missing", "child", null, Map.of(), Map.of())),
                Map.of()
        );
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:bad"),
                "Bad",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of()
        );

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertTrue(report.hasErrors());
        assertEquals(DiagnosticSeverity.ERROR, report.diagnostics().getFirst().severity());
        assertTrue(report.diagnostics().getFirst().message().contains("child"));
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.validation.BlueprintValidatorTest
```

Expected: FAIL because validation types do not exist.

- [ ] **Step 3: Implement validator**

Create `DiagnosticSeverity.java`:

```java
package dev.vfyjxf.skyprint.core.validation;

public enum DiagnosticSeverity {
    ERROR,
    WARNING,
    INFO
}
```

Create `Diagnostic.java`:

```java
package dev.vfyjxf.skyprint.core.validation;

public record Diagnostic(
        DiagnosticSeverity severity,
        String code,
        String message,
        String location
) {
    public Diagnostic {
        if (severity == null) {
            throw new IllegalArgumentException("Diagnostic severity must not be null");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Diagnostic code must not be blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Diagnostic message must not be blank");
        }
        location = location == null ? "" : location;
    }
}
```

Create `ValidationReport.java`:

```java
package dev.vfyjxf.skyprint.core.validation;

import java.util.ArrayList;
import java.util.List;

public final class ValidationReport {
    private final List<Diagnostic> diagnostics = new ArrayList<>();

    public static ValidationReport empty() {
        return new ValidationReport();
    }

    public void add(Diagnostic diagnostic) {
        diagnostics.add(diagnostic);
    }

    public List<Diagnostic> diagnostics() {
        return List.copyOf(diagnostics);
    }

    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == DiagnosticSeverity.ERROR);
    }
}
```

Create `BlueprintValidator.java`:

```java
package dev.vfyjxf.skyprint.core.validation;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;

import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

public final class BlueprintValidator {
    public ValidationReport validateStructure(BlueprintDocument document) {
        ValidationReport report = ValidationReport.empty();
        Set<String> moduleIds = document.modules().stream().map(BlueprintModule::id).collect(Collectors.toSet());
        Set<String> seen = new HashSet<>();
        for (BlueprintModule module : document.modules()) {
            if (!seen.add(module.id())) {
                report.add(new Diagnostic(
                        DiagnosticSeverity.ERROR,
                        "duplicate_module",
                        "Duplicate module id: " + module.id(),
                        "module:" + module.id()
                ));
            }
            validateModuleReferences(module, moduleIds, report);
        }
        return report;
    }

    private void validateModuleReferences(BlueprintModule module, Set<String> moduleIds, ValidationReport report) {
        for (ModuleInstance instance : module.instances()) {
            if (!moduleIds.contains(instance.moduleId())) {
                report.add(new Diagnostic(
                        DiagnosticSeverity.ERROR,
                        "missing_module",
                        "Module instance " + instance.id() + " references missing module " + instance.moduleId(),
                        "module:" + module.id() + "/instance:" + instance.id()
                ));
            }
        }
    }
}
```

- [ ] **Step 4: Run validation tests**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.validation.BlueprintValidatorTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/validation blueprint-core/src/test/java/dev/blueprint/core/validation/BlueprintValidatorTest.java
git commit -m "feat(core): add structural validation reports"
```

## Task 7: Material Reports And Placement Ordering

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/material/MaterialReportTest.java`
- Create: `blueprint-core/src/test/java/dev/blueprint/core/placement/PlacementPlannerTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/material/MaterialRequirement.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/material/MaterialReport.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/placement/PlacementPlan.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/placement/PlacementPlanner.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/placement/PlacementStep.java`

- [ ] **Step 1: Write failing tests**

Create `MaterialReportTest.java`:

```java
package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MaterialReportTest {
    @Test
    void aggregatesMatchingRequirements() {
        MaterialReport report = MaterialReport.of(List.of(
                new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 3, false),
                new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 4, false),
                new MaterialRequirement(ResourceKey.parse("minecraft:diamond_pickaxe"), 1, true)
        ));

        assertEquals(7, report.quantity(ResourceKey.parse("minecraft:stone")));
        assertEquals(1, report.quantity(ResourceKey.parse("minecraft:diamond_pickaxe")));
        assertEquals(1, report.nonConsumed().size());
    }
}
```

Create `PlacementPlannerTest.java`:

```java
package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlacementPlannerTest {
    @Test
    void ordersDependenciesBeforeDependents() {
        BlueprintNode support = new BlueprintNode(
                "support",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.IDENTITY,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.REQUIRE_EMPTY,
                List.of()
        );
        BlueprintNode torch = new BlueprintNode(
                "torch",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 1, 0),
                Transform.IDENTITY,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.REQUIRE_EMPTY,
                List.of("support")
        );

        PlacementPlan plan = new PlacementPlanner().plan(List.of(torch, support));

        assertEquals("support", plan.steps().get(0).nodeId());
        assertEquals("torch", plan.steps().get(1).nodeId());
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.material.MaterialReportTest --tests dev.vfyjxf.skyprint.core.placement.PlacementPlannerTest
```

Expected: FAIL because material and placement classes do not exist.

- [ ] **Step 3: Implement material and placement classes**

Create `MaterialRequirement.java`:

```java
package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

public record MaterialRequirement(ResourceKey item, long quantity, boolean nonConsumed) {
    public MaterialRequirement {
        if (item == null) {
            throw new IllegalArgumentException("Material item must not be null");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("Material quantity must be positive");
        }
    }
}
```

Create `MaterialReport.java`:

```java
package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record MaterialReport(Map<ResourceKey, Long> consumed, Map<ResourceKey, Long> nonConsumed) {
    public MaterialReport {
        consumed = Map.copyOf(consumed);
        nonConsumed = Map.copyOf(nonConsumed);
    }

    public static MaterialReport of(List<MaterialRequirement> requirements) {
        Map<ResourceKey, Long> consumed = new LinkedHashMap<>();
        Map<ResourceKey, Long> nonConsumed = new LinkedHashMap<>();
        for (MaterialRequirement requirement : requirements) {
            Map<ResourceKey, Long> target = requirement.nonConsumed() ? nonConsumed : consumed;
            target.merge(requirement.item(), requirement.quantity(), Long::sum);
        }
        return new MaterialReport(consumed, nonConsumed);
    }

    public long quantity(ResourceKey item) {
        return consumed.getOrDefault(item, 0L) + nonConsumed.getOrDefault(item, 0L);
    }
}
```

Create `PlacementStep.java`:

```java
package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import java.util.List;

public record PlacementStep(String nodeId, Vec3i position, PlacementStrategy strategy, List<String> dependsOn) {
    public PlacementStep {
        if (nodeId == null || nodeId.isBlank()) {
            throw new IllegalArgumentException("Placement step node id must not be blank");
        }
        if (position == null) {
            throw new IllegalArgumentException("Placement step position must not be null");
        }
        if (strategy == null) {
            throw new IllegalArgumentException("Placement step strategy must not be null");
        }
        dependsOn = List.copyOf(dependsOn == null ? List.of() : dependsOn);
    }
}
```

Create `PlacementPlan.java`:

```java
package dev.vfyjxf.skyprint.core.placement;

import java.util.List;

public record PlacementPlan(List<PlacementStep> steps) {
    public PlacementPlan {
        steps = List.copyOf(steps);
    }
}
```

Create `PlacementPlanner.java`:

```java
package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.model.BlueprintNode;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

public final class PlacementPlanner {
    public PlacementPlan plan(List<BlueprintNode> nodes) {
        Map<String, BlueprintNode> byId = new LinkedHashMap<>();
        for (BlueprintNode node : nodes) {
            byId.put(node.id(), node);
        }
        List<PlacementStep> steps = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (BlueprintNode node : nodes) {
            visit(node, byId, visiting, visited, steps);
        }
        return new PlacementPlan(steps);
    }

    private void visit(
            BlueprintNode node,
            Map<String, BlueprintNode> byId,
            Set<String> visiting,
            Set<String> visited,
            List<PlacementStep> steps
    ) {
        if (visited.contains(node.id())) {
            return;
        }
        if (!visiting.add(node.id())) {
            throw new IllegalArgumentException("Cyclic placement dependency at node " + node.id());
        }
        for (String dependencyId : node.dependsOn()) {
            BlueprintNode dependency = byId.get(dependencyId);
            if (dependency == null) {
                throw new IllegalArgumentException("Missing placement dependency " + dependencyId + " for " + node.id());
            }
            visit(dependency, byId, visiting, visited, steps);
        }
        visiting.remove(node.id());
        visited.add(node.id());
        steps.add(new PlacementStep(node.id(), node.position(), node.placementStrategy(), node.dependsOn()));
    }
}
```

- [ ] **Step 4: Run material and placement tests**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.material.MaterialReportTest --tests dev.vfyjxf.skyprint.core.placement.PlacementPlannerTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/material blueprint-core/src/main/java/dev/blueprint/core/placement blueprint-core/src/test/java/dev/blueprint/core/material/MaterialReportTest.java blueprint-core/src/test/java/dev/blueprint/core/placement/PlacementPlannerTest.java
git commit -m "feat(core): add material reports and placement planning"
```

## Task 8: `.fblueprint` ZIP Storage Skeleton

**Files:**
- Create: `blueprint-core/src/test/java/dev/blueprint/core/storage/BlueprintStorageTest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/storage/BlueprintManifest.java`
- Create: `blueprint-core/src/main/java/dev/blueprint/core/storage/BlueprintStorage.java`

- [ ] **Step 1: Write failing storage test**

Create `BlueprintStorageTest.java`:

```java
package dev.vfyjxf.skyprint.core.storage;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class BlueprintStorageTest {
    @TempDir
    Path tempDir;

    @Test
    void writesAndReadsManifestAndModuleData() throws Exception {
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:crusher_line"),
                "Crusher Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1")
        );
        Path file = tempDir.resolve("crusher_line.fblueprint");

        new BlueprintStorage().write(file, document);
        BlueprintManifest manifest = new BlueprintStorage().readManifest(file);
        BlueprintDocument loaded = new BlueprintStorage().read(file);

        assertTrue(Files.size(file) > 0);
        assertEquals("blueprint:crusher_line", manifest.id().toString());
        assertEquals("Crusher Line", loaded.name());
        assertEquals(1, loaded.modules().size());
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.storage.BlueprintStorageTest
```

Expected: FAIL because storage types do not exist.

- [ ] **Step 3: Implement ZIP storage**

Create `BlueprintManifest.java`:

```java
package dev.vfyjxf.skyprint.core.storage;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.List;
import java.util.Map;

public record BlueprintManifest(
        ResourceKey id,
        String name,
        String formatVersion,
        String createdMinecraftVersion,
        String createdModVersion,
        List<String> modules,
        Map<String, String> adapterVersions
) {
    public BlueprintManifest {
        modules = List.copyOf(modules == null ? List.of() : modules);
        adapterVersions = Map.copyOf(adapterVersions == null ? Map.of() : adapterVersions);
    }
}
```

Create `BlueprintStorage.java`:

```java
package dev.vfyjxf.skyprint.core.storage;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.JsonSerializer;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class BlueprintStorage {
    private final ObjectMapper mapper = mapper();

    public void write(Path target, BlueprintDocument document) throws IOException {
        Path temp = target.resolveSibling(target.getFileName() + ".tmp");
        Files.createDirectories(target.toAbsolutePath().getParent());
        try (OutputStream output = Files.newOutputStream(temp);
             ZipOutputStream zip = new ZipOutputStream(output)) {
            writeJson(zip, "manifest.json", manifest(document));
            for (BlueprintModule module : document.modules()) {
                writeJson(zip, "modules/" + module.id() + "/module.json", module);
                writeJson(zip, "modules/" + module.id() + "/nodes/0_0_0.bin", module.nodes());
            }
        }
        Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    public BlueprintManifest readManifest(Path source) throws IOException {
        try (InputStream input = Files.newInputStream(source);
             ZipInputStream zip = new ZipInputStream(input)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().equals("manifest.json")) {
                    return mapper.readValue(zip, BlueprintManifest.class);
                }
            }
        }
        throw new IOException("Missing manifest.json in " + source);
    }

    public BlueprintDocument read(Path source) throws IOException {
        try (InputStream input = Files.newInputStream(source);
             ZipInputStream zip = new ZipInputStream(input)) {
            BlueprintManifest manifest = null;
            java.util.ArrayList<BlueprintModule> modules = new java.util.ArrayList<>();
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (entry.getName().equals("manifest.json")) {
                    manifest = mapper.readValue(zip, BlueprintManifest.class);
                } else if (entry.getName().endsWith("/module.json")) {
                    modules.add(mapper.readValue(zip, BlueprintModule.class));
                }
            }
            if (manifest == null) {
                throw new IOException("Missing manifest.json in " + source);
            }
            return new BlueprintDocument(
                    manifest.id(),
                    manifest.name(),
                    manifest.formatVersion(),
                    manifest.createdMinecraftVersion(),
                    manifest.createdModVersion(),
                    modules,
                    manifest.adapterVersions()
            );
        }
    }

    private BlueprintManifest manifest(BlueprintDocument document) {
        return new BlueprintManifest(
                document.id(),
                document.name(),
                document.formatVersion(),
                document.createdMinecraftVersion(),
                document.createdModVersion(),
                document.modules().stream().map(BlueprintModule::id).toList(),
                document.adapterVersions()
        );
    }

    private void writeJson(ZipOutputStream zip, String name, Object value) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        mapper.writeValue(zip, value);
        zip.closeEntry();
    }

    private static ObjectMapper mapper() {
        SimpleModule module = new SimpleModule();
        module.addSerializer(ResourceKey.class, new JsonSerializer<>() {
            @Override
            public void serialize(ResourceKey value, JsonGenerator generator, SerializerProvider serializers) throws IOException {
                generator.writeString(value.toString());
            }
        });
        module.addDeserializer(ResourceKey.class, new JsonDeserializer<>() {
            @Override
            public ResourceKey deserialize(JsonParser parser, DeserializationContext context) throws IOException {
                return ResourceKey.parse(parser.getValueAsString());
            }
        });
        return new ObjectMapper()
                .registerModule(module)
                .enable(SerializationFeature.INDENT_OUTPUT);
    }
}
```

- [ ] **Step 4: Run storage tests**

Run:

```bash
./gradlew :blueprint-core:test --tests dev.vfyjxf.skyprint.core.storage.BlueprintStorageTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-core/src/main/java/dev/blueprint/core/storage blueprint-core/src/test/java/dev/blueprint/core/storage/BlueprintStorageTest.java
git commit -m "feat(core): add blueprint zip storage"
```

## Task 9: Runtime API Interfaces

**Files:**
- Create: `blueprint-api/src/main/java/dev/blueprint/api/adapter/CaptureAdapter.java`
- Create: `blueprint-api/src/main/java/dev/blueprint/api/adapter/PlacementAdapter.java`
- Create: `blueprint-api/src/main/java/dev/blueprint/api/adapter/PreviewAdapter.java`
- Create: `blueprint-api/src/main/java/dev/blueprint/api/material/MaterialResolver.java`
- Create: `blueprint-api/src/main/java/dev/blueprint/api/policy/PlacementPolicy.java`
- Create: `blueprint-api/src/main/java/dev/blueprint/api/schema/NodeSchema.java`

- [ ] **Step 1: Add API contracts**

Create `CaptureAdapter.java`:

```java
package dev.vfyjxf.skyprint.api.adapter;

import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;

public interface CaptureAdapter<C> {
    boolean supports(C candidate);

    CaptureResult capture(C candidate);

    record CaptureResult(List<BlueprintNode> nodes, ValidationReport report) {
        public CaptureResult {
            nodes = List.copyOf(nodes);
        }
    }
}
```

Create `PlacementAdapter.java`:

```java
package dev.vfyjxf.skyprint.api.adapter;

import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface PlacementAdapter<W> {
    ValidationReport dryRun(W world, BlueprintNode node);

    ValidationReport place(W world, BlueprintNode node);
}
```

Create `PreviewAdapter.java`:

```java
package dev.vfyjxf.skyprint.api.adapter;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;

public interface PreviewAdapter {
    ResourceKey nodeType();

    PreviewShape preview(BlueprintNode node);

    record PreviewShape(ResourceKey renderType, int colorArgb, boolean translucent) {
    }
}
```

Create `MaterialResolver.java`:

```java
package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;

import java.util.List;

public interface MaterialResolver {
    List<MaterialRequirement> resolve(BlueprintNode node);
}
```

Create `PlacementPolicy.java`:

```java
package dev.vfyjxf.skyprint.api.policy;

import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface PlacementPolicy<C> {
    ValidationReport check(C context, PlacementPlan plan);
}
```

Create `NodeSchema.java`:

```java
package dev.vfyjxf.skyprint.api.schema;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.Map;

public record NodeSchema(ResourceKey nodeType, int schemaVersion, Map<String, FieldType> fields) {
    public NodeSchema {
        fields = Map.copyOf(fields);
    }

    public enum FieldType {
        STRING,
        NUMBER,
        BOOLEAN,
        LIST,
        MAP,
        BINARY,
        RESOURCE_ID
    }
}
```

- [ ] **Step 2: Compile API**

Run:

```bash
./gradlew :blueprint-api:compileJava
```

Expected: PASS.

- [ ] **Step 3: Commit**

```bash
git add blueprint-api/src/main/java
git commit -m "feat(api): add adapter extension contracts"
```

## Task 10: Testkit Fixtures

**Files:**
- Create: `blueprint-testkit/src/test/java/dev/blueprint/testkit/BlueprintFixturesTest.java`
- Create: `blueprint-testkit/src/main/java/dev/blueprint/testkit/BlueprintFixtures.java`

- [ ] **Step 1: Write failing fixture test**

Create `BlueprintFixturesTest.java`:

```java
package dev.vfyjxf.skyprint.testkit;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class BlueprintFixturesTest {
    @Test
    void createsSingleBlockDocument() {
        assertEquals("blueprint:test_line", BlueprintFixtures.singleBlockDocument().id().toString());
        assertEquals(1, BlueprintFixtures.singleBlockDocument().modules().getFirst().nodes().size());
    }
}
```

- [ ] **Step 2: Run tests to verify failure**

Run:

```bash
./gradlew :blueprint-testkit:test --tests dev.vfyjxf.skyprint.testkit.BlueprintFixturesTest
```

Expected: FAIL because `BlueprintFixtures` does not exist.

- [ ] **Step 3: Add fixtures**

Create `BlueprintFixtures.java`:

```java
package dev.vfyjxf.skyprint.testkit;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BlueprintFixtures {
    private BlueprintFixtures() {
    }

    public static BlueprintDocument singleBlockDocument() {
        BlueprintNode node = new BlueprintNode(
                "stone",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.IDENTITY,
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                Set.of("fixture"),
                PlacementStrategy.REQUIRE_EMPTY,
                List.of()
        );
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(node),
                List.of(),
                List.of(),
                Map.of()
        );
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_line"),
                "Test Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of("blueprint:block", "1")
        );
    }
}
```

- [ ] **Step 4: Run fixture test**

Run:

```bash
./gradlew :blueprint-testkit:test --tests dev.vfyjxf.skyprint.testkit.BlueprintFixturesTest
```

Expected: PASS.

- [ ] **Step 5: Commit**

```bash
git add blueprint-testkit/src/main/java blueprint-testkit/src/test/java
git commit -m "testkit: add blueprint fixtures"
```

## Task 11: NeoForge Module Smoke Test

**Files:**
- Create: `blueprint-neoforge/src/main/java/dev/blueprint/neoforge/BlueprintMod.java`
- Create: `blueprint-neoforge/src/test/java/dev/blueprint/neoforge/NeoForgeUnitSmokeTest.java`

- [ ] **Step 1: Add mod entrypoint**

Create `BlueprintMod.java`:

```java
package dev.vfyjxf.skyprint.neoforge;

import net.neoforged.fml.common.Mod;

@Mod(BlueprintMod.MOD_ID)
public final class BlueprintMod {
    public static final String MOD_ID = "blueprint";

    public BlueprintMod() {
    }
}
```

- [ ] **Step 2: Add NeoForge-aware JUnit smoke test**

Create `NeoForgeUnitSmokeTest.java`:

```java
package dev.vfyjxf.skyprint.neoforge;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class NeoForgeUnitSmokeTest {
    @Test
    void minecraftClassesAreAvailableInUnitTests() {
        BlockPos pos = new BlockPos(1, 2, 3);
        assertEquals(2, pos.getY());
    }
}
```

- [ ] **Step 3: Run NeoForge test**

Run:

```bash
./gradlew :blueprint-neoforge:test --tests dev.vfyjxf.skyprint.neoforge.NeoForgeUnitSmokeTest
```

Expected: PASS. If dependency resolution fails because the local environment has no network access, rerun the same command with network approval in the execution session.

- [ ] **Step 4: Commit**

```bash
git add blueprint-neoforge/src/main/java blueprint-neoforge/src/test/java
git commit -m "build(neoforge): verify moddev junit setup"
```

## Task 12: Full Verification

**Files:**
- No new files.

- [ ] **Step 1: Run all tests**

Run:

```bash
./gradlew test
```

Expected: `BUILD SUCCESSFUL`.

- [ ] **Step 2: Confirm core has no Minecraft imports**

Run:

```bash
rg -n "net\\.minecraft|net\\.neoforged|NBT|BlockPos|BlockState" blueprint-core blueprint-api
```

Expected: no matches.

- [ ] **Step 3: Check git status**

Run:

```bash
git status --short
```

Expected: no output.

## Self-Review Checklist

- Spec coverage: This plan covers the core model, data abstraction, module transform foundation, validation report foundation, material report foundation, placement planning foundation, ZIP-based `.fblueprint` storage skeleton, API contracts, testkit, and NeoForge/JUnit toolchain proof.
- Known remaining spec areas for separate plans: commands, server library service, vanilla adapters, capture sessions, placement executors, network preview packets, client projection renderer, ephemeral server tests, and GameTest fixtures.
- Completion scan: no unfinished markers or unnamed implementation steps are present.
- Type consistency: class names used in tests match the classes introduced in the implementation steps.
