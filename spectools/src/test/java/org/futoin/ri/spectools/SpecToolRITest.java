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

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import org.futoin.api.ExtError;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

class SpecToolRITest {
    @Test
    void defaultGlobalCache() throws Throwable {
        var specTool = new SpecToolRI();
        assertThat(specTool.instanceCache()).isSameAs(specTool.globalCache());
    }

    @Test
    void proxyInstanceCache() throws Throwable {
        var specTool = new SpecToolRI(true);
        assertThat(specTool.instanceCache()).isNotSameAs(specTool.globalCache());
    }

    @Test
    void failFind() throws Throwable {
        var specTool = new SpecToolRI(true);

        specTool.addFileProvider();
        specTool.addSpecDir(
                SpecToolRITest.class.getResource("/testrepo/README.txt").toURI());

        var outErrors = new ArrayList<String>();
        var spec = specTool.loadIface("com.example.test:0.9", (errs) -> outErrors.addAll(errs));
        assertThat(spec).isEmpty();
    }

    @Test
    void missingProvider() throws Throwable {
        var specTool = new SpecToolRI(true);

        specTool.addSpecDir(
                SpecToolRITest.class.getResource("/testrepo/README.txt").toURI());

        var outErrors = new ArrayList<String>();

        assertThrows(IllegalStateException.class, () -> {
            specTool.loadIface("com.example.test:0.9", (errs) -> outErrors.addAll(errs));
        });
    }

    @Test
    void invalidIfaceVer() throws Throwable {
        var specTool = new SpecToolRI(true);

        var outErrors = new ArrayList<String>();

        assertThrows(IllegalStateException.class, () -> {
            specTool.loadIface("com.example.Test:0.9", (errs) -> outErrors.addAll(errs));
        });
    }

    @Test
    void doubleFind() throws Throwable {
        var specTool = new SpecToolRI(true);

        specTool.addFileProvider();
        specTool.setSpecDirs(
                List.of(SpecToolRITest.class.getResource("/testrepo/README.txt").toURI()));

        var outErrors = new ArrayList<String>();
        var spec_1 = specTool.loadIface("com.example.test:1.0", (errs) -> outErrors.addAll(errs));
        var spec_cache = specTool.instanceCache().get("com.example.test:1.0");
        var spec_2 = specTool.loadIface("com.example.test:1.0", (errs) -> outErrors.addAll(errs));

        assertThat(spec_1).isNotEmpty();
        assertThat(spec_cache).isNotEmpty();
        assertThat(spec_2).isNotEmpty();
        // assertThat(spec_1.get()).isSameAs(spec_2.get());
    }

    @Test
    void fileProviderTest() throws Throwable {
        var specTool = new SpecToolRI(true);

        assertThat(specTool.instanceCache().get("com.example.test:1.0")).isEmpty();

        specTool.addFileProvider();
        // also viable - Path.of("src/test/resources/testrepo").toAbsolutePath().toUri())
        specTool.addSpecDir(
                SpecToolRITest.class.getResource("/testrepo/README.txt").toURI());

        var outErrors = new ArrayList<String>();
        var spec1_0 = specTool.loadIface("com.example.test:1.0", (errs) -> outErrors.addAll(errs));
        var spec1_1 = specTool.loadIface("com.example.test:1.1", (errs) -> outErrors.addAll(errs));

        assertThat(outErrors.stream().toArray()).isEmpty();

        assertThat(spec1_0).hasValueSatisfying((spec) -> {
            assertThat(spec.iface()).isEqualTo("com.example.test");
            assertThat(spec.version().text()).isEqualTo("1.0");
        });

        assertThat(spec1_1).hasValueSatisfying((spec) -> {
            assertThat(spec.iface()).isEqualTo("com.example.test");
            assertThat(spec.version().text()).isEqualTo("1.1");
        });
    }

    @Test
    void httpProviderTest() throws Throwable {
        var server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);

        try {
            var port = server.getAddress().getPort();
            var root = Path.of("src/test/resources").toAbsolutePath();

            server.createContext("/", (xchange) -> {
                var path = root.resolve(xchange.getRequestURI().getPath().substring(1))
                        .normalize();

                if (!path.startsWith(root) || !Files.exists(path) || Files.isDirectory(path)) {
                    xchange.sendResponseHeaders(404, -1);
                } else {
                    byte[] bytes = Files.readAllBytes(path);
                    xchange.sendResponseHeaders(200, bytes.length);
                    try (var os = xchange.getResponseBody()) {
                        os.write(bytes);
                    }
                }
                xchange.close();
            });

            server.start();

            // ---
            var specTool = new SpecToolRI(true);

            assertThat(specTool.instanceCache().get("com.example.test:1.0")).isEmpty();

            specTool.addHttpProvider();
            specTool.addSpecDir(
                    URI.create(MessageFormat.format("http://localhost:{0}/testrepo/", Integer.toString(port))));

            var outErrors = new ArrayList<String>();
            var spec1_0 = specTool.loadIface("com.example.test:1.0", (errs) -> outErrors.addAll(errs));
            var spec1_1 = specTool.loadIface("com.example.test:1.1", (errs) -> outErrors.addAll(errs));

            assertThat(outErrors.stream().toArray()).isEmpty();

            assertThat(spec1_0).hasValueSatisfying((spec) -> {
                assertThat(spec.iface()).isEqualTo("com.example.test");
                assertThat(spec.version().text()).isEqualTo("1.0");
            });

            assertThat(spec1_1).hasValueSatisfying((spec) -> {
                assertThat(spec.iface()).isEqualTo("com.example.test");
                assertThat(spec.version().text()).isEqualTo("1.1");
            });
        } catch (ExtError ex) {
            System.err.println(ex.getErrorInfo());
            throw ex;
        } finally {
            server.stop(1);
        }
    }

    @Disabled("TODO: implement JAR provider")
    @Test
    void jarProviderTest() throws Throwable {
        var specTool = new SpecToolRI(true);

        assertThat(specTool.instanceCache().get("com.example.test:1.0")).isEmpty();

        specTool.addJarProvider();
        specTool.addSpecDir(SpecToolRI.class.getResource("/testrepo/README.txt").toURI());

        var outErrors = new ArrayList<String>();
        var spec1_0 = specTool.loadIface("com.example.test:1.0", (errs) -> outErrors.addAll(errs));
        var spec1_1 = specTool.loadIface("com.example.test:1.1", (errs) -> outErrors.addAll(errs));

        assertThat(outErrors.stream().toArray()).isEmpty();

        assertThat(spec1_0).hasValueSatisfying((spec) -> {
            assertThat(spec.iface()).isEqualTo("com.example.test");
            assertThat(spec.version().text()).isEqualTo("1.0");
        });

        assertThat(spec1_1).hasValueSatisfying((spec) -> {
            assertThat(spec.iface()).isEqualTo("com.example.test");
            assertThat(spec.version().text()).isEqualTo("1.1");
        });
    }
}
