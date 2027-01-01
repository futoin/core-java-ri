/*
 * Copyright 2026-2027 FutoIn Project (https://futoin.org)
 * Copyright 2026-2027 Andrey Galkin <andrey@futoin.org>
 *
 * Licensed under the FutoIn Public License 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://specs.futoin.org/LICENSE.txt
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.futoin.ri.spectools;

import static org.assertj.core.api.Assertions.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import org.apache.commons.io.FileUtils;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RepoCompilerRITest {
    @Test
    void testCompile(@TempDir Path tempDir) throws Exception {
        FileUtils.copyDirectory(Paths.get("src/test/resources/testrepo").toFile(), tempDir.toFile());
        Files.writeString(tempDir.resolve("draft/index.md"), "TEST_INDEX");
        {
            var repoCompiler = RepoCompilerRI.create(tempDir);
            var outErrors = new ArrayList<>();
            var res = repoCompiler.compileAllSpecs((errors) -> outErrors.addAll(errors));

            var repoResult = Paths.get("/tmp/post-repo-compile");

            if (Files.exists(repoResult)) {
                FileUtils.deleteDirectory(repoResult.toFile());
            }

            FileUtils.copyDirectory(tempDir.toFile(), repoResult.toFile());

            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo:final/broken_json.md: missing 'iface' name",
                "repo:final/broken_json.md: failed to parse either as JSON or YAML",
                """
                repo:final/broken_json.md: Unexpected character ('[' (code 91)): was expecting either valid name character (for unquoted name) or double-quote (for quoted) to start property name
                 at [Source: (String)"
                    {"iface": "some", [ {}
                "; line: 2, column: 23]""",
                """
                repo:final/broken_json.md: Expected a property name (Scalar value in YAML), got this instead: +SEQ []
                 at [Source: (StringReader); line: 2, column: 24]""",
                "repo:final/broken_json.md: spec: invalid iface name: 'some'",
                "repo:final/broken_json.md: spec: unknown FTN3 spec section: 'unknown'",
                "repo:final/broken_json.md: spec end not found: '=END OF SPEC='",
                "repo:final/iface_end.md: iface end tag without start tag line 3",
                "repo:final/invalid_schema_tag.md: invalid schema start tag at line 3",
                "repo:final/nested_iface.md: new iface tag in the middle of existing at line 5",
                "repo:final/nested_schema.md: new schema tag in the middle of existing at line 5",
                "repo:final/no_header.md: found spec header end without Version tag.",
                "repo:final/schema_end.md: schema end tag without start tag line 3",
                "repo:draft/index.md: spec end not found: '=END OF SPEC='",
                "repo:draft/other_spec.md: spec end not found: '=END OF SPEC='",
            });
            assertFalse(res);

            assertTrue(Files.exists(tempDir.resolve("draft/meta/com.example.some.base-0.1-iface.json")));
            assertTrue(Files.isSymbolicLink(tempDir.resolve("draft/meta/com.example.some.base-0-iface.json")));
            assertTrue(Files.isSymbolicLink(tempDir.resolve("draft/meta/com.example.some.base-iface.json")));
            assertTrue(Files.exists(tempDir.resolve("draft/meta/com.example.some.derived-0.1-iface.json")));
            assertTrue(Files.exists(tempDir.resolve("draft/meta/com.example.some.import-0.1-iface.json")));
            assertTrue(Files.exists(tempDir.resolve("draft/meta/example-broken-0.1-schema.json")));
            assertTrue(Files.exists(tempDir.resolve("draft/meta/example-futoin-request-0.1-schema.json")));

            outErrors.clear();
            res = repoCompiler.compileSpec(tempDir.resolve("draft/some_spec.md"), (errors) -> outErrors.addAll(errors));
            assertThat(outErrors).isEmpty();
            assertTrue(res);

            outErrors.clear();
            res = repoCompiler.validateMetaFile(
                    tempDir.resolve("draft/meta/example-futoin-request-0.1-schema.json"), (errors) -> outErrors.addAll(errors));
            assertThat(outErrors).isEmpty();
            assertTrue(res);

            outErrors.clear();
            res = repoCompiler.validateMetaFile(
                    tempDir.resolve("draft/meta/com.example.some.base-0.1-iface.json"), (errors) -> outErrors.addAll(errors));
            assertThat(outErrors).isEmpty();
            assertTrue(res);

            outErrors.clear();
            res = repoCompiler.validateAllMeta((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo:final/meta/com.example.test-1.0-iface.json: Failed to load spec: 'com.example.import:1.0'",
                "repo:final/meta/com.example.test-1.0-iface.json: spec: Failed to load spec import:'com.example.import:1.0'"
            });
            assertFalse(res);

            var specTool = new SpecToolRI(true);
            specTool.addFileProvider();
            specTool.addSpecDir(tempDir.toUri());
            var iface = specTool.loadIface("com.example.some.derived:0.1", (errors) -> outErrors.addAll(errors))
                    .get();
            assertEquals("0.1", iface.version().text());
            assertEquals("com.example.some.base:0.1", iface.inherit().get().ifacever());
            assertEquals(
                    "com.example.some.import:0.1", iface.imports().get().get(0).ifacever());
        }
    }

    @Test
    void noRepoRoot(@TempDir Path tempDir) throws Exception {
        {
            var repoCompiler = RepoCompilerRI.create(tempDir.resolve("missing"));
            var outErrors = new ArrayList<>();
            var res = repoCompiler.compileAllSpecs((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: Repository root does not exist",
            });
            assertFalse(res);

            outErrors.clear();
            res = repoCompiler.compileSpec(tempDir.resolve("draft/somespec.md"), (errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: The file must be under 'draft' or 'final' sub-tree: ../draft/somespec.md",
            });
            assertFalse(res);

            outErrors.clear();
            res = repoCompiler.validateAllMeta((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: Repository root does not exist",
            });
            assertFalse(res);

            outErrors.clear();
            res = repoCompiler.validateMetaFile(
                    tempDir.resolve("draft/meta/iface-iface.json"), (errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: The file must be under 'draft' or 'final' sub-tree: ../draft/meta/iface-iface.json",
            });
            assertFalse(res);
        }
    }

    @Test
    void noRepoTrees(@TempDir Path tempDir) throws Exception {
        Files.write(tempDir.resolve("final"), new byte[] {1, 2, 3});
        {
            var repoCompiler = RepoCompilerRI.create(tempDir);
            var outErrors = new ArrayList<>();
            var res = repoCompiler.compileAllSpecs((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: 'final' is not a directory", "repo: 'draft' tree is missing",
            });
            assertFalse(res);

            outErrors.clear();
            res = repoCompiler.validateAllMeta((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: 'final/meta' tree is missing", "repo: 'draft/meta' tree is missing",
            });
            assertFalse(res);
        }
    }

    @Test
    void emptyRepo(@TempDir Path tempDir) throws Exception {
        Files.createDirectory(tempDir.resolve("final"));
        Files.createDirectory(tempDir.resolve("draft"));
        Files.createDirectory(tempDir.resolve("tpl"));
        {
            var repoCompiler = RepoCompilerRI.create(tempDir);
            var outErrors = new ArrayList<>();
            var res = repoCompiler.compileAllSpecs((errors) -> outErrors.addAll(errors));
            assertThat(outErrors).isEmpty();
            assertTrue(res);

            Files.write(tempDir.resolve("final/meta"), new byte[] {1, 2, 3});
            outErrors.clear();
            res = repoCompiler.validateAllMeta((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: 'final/meta' is not a directory", "repo: 'draft/meta' tree is missing",
            });
            assertFalse(res);

            Files.delete(tempDir.resolve("final/meta"));
            Files.createDirectory(tempDir.resolve("final").resolve("meta"));
            outErrors.clear();
            res = repoCompiler.validateAllMeta((errors) -> outErrors.addAll(errors));
            assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
                "repo: 'draft/meta' tree is missing",
            });
            assertFalse(res);

            Files.createDirectory(tempDir.resolve("draft").resolve("meta"));
            outErrors.clear();
            res = repoCompiler.validateAllMeta((errors) -> outErrors.addAll(errors));
            assertThat(outErrors).isEmpty();
            assertTrue(res);
        }
    }
}
