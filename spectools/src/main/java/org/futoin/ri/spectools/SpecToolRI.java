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

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.text.MessageFormat;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.SpecTool;
import tools.jackson.core.json.JsonFactory;

/**
 * SpecTool reference implementation for Java technology
 */
public final class SpecToolRI implements SpecTool {
    /**
     * class logger
     * @hidden
     */
    private static Logger LOGGER = Logger.getLogger(SpecToolRI.class.getName());

    /**
     * IfaceSpec runtime persistent cache Reference Implementation
     */
    public static class IfaceCacheRI implements IfaceCache {
        /** Concurrent cache */
        private final ConcurrentHashMap<String, IfaceSpec> map_ = new ConcurrentHashMap<>();

        /**
         * C-tor
         * @hidden
         */
        public IfaceCacheRI() {}

        /**
         * {@inheritDoc}
         */
        public Optional<IfaceSpec> get(String ifaceVer) {
            return Optional.ofNullable(map_.get(ifaceVer));
        }

        /**
         * {@inheritDoc}
         */
        public void store(IfaceSpec ifaceSpec) {
            map_.putIfAbsent(ifaceSpec.ifacever(), ifaceSpec);
        }
    }

    /**
     * IfaceSpec cache Reference Implementation
     * with proxy option for common upstream cache.
     *
     * Use when reading foreign objects.
     */
    public static class ProxyIfaceCacheRI extends IfaceCacheRI {
        /** Upstream cache */
        private IfaceCache upstream_;

        /**
         * C-tor with upstream delegation for misses.
         * @param upstream Upstream cache
         */
        public ProxyIfaceCacheRI(IfaceCache upstream) {
            upstream_ = upstream;
        }

        /**
         * {@inheritDoc}
         */
        @Override
        public Optional<IfaceSpec> get(String ifaceVer) {
            return Optional.ofNullable(
                    super.get(ifaceVer).orElseGet(() -> upstream_.get(ifaceVer).orElse(null)));
        }
    }

    /** Global iface cache */
    private static final IfaceCacheRI GLOBAL_CACHE = new IfaceCacheRI();

    /** Local iface cache */
    private final IfaceCacheRI instanceCache_;

    /** Concurrent spec search paths */
    private final List<URI> specDirs_ = new CopyOnWriteArrayList<>();

    /** Read-only concurrent view for search paths */
    private final List<URI> specDirsView_ = Collections.unmodifiableList(specDirs_);

    /** Supported spec sub-trees */
    private final List<String> specSubTrees_;

    /** Scheme providers */
    private final ConcurrentHashMap<String, SchemeProvider> schemeProviders_ = new ConcurrentHashMap<>();

    /** Foreign JSON helpers */
    private final JsonFactory jsonFactory_ = SpecParserRI.createJsonFactory();

    /**
     * Package utility access
     * @return jackson factory
     * @hidden
     */
    JsonFactory jsonFactory() {
        return jsonFactory_;
    }

    /**
     * Default c-tor for common shared global cache
     */
    public SpecToolRI() {
        this(false);
    }

    /**
     * Default c-tor with option to configure a cache only for this instance.
     * @param useInstanceCache if true, setup instance cache
     */
    public SpecToolRI(boolean useInstanceCache) {
        this(useInstanceCache, true);
    }

    /**
     * Default c-tor with option to configure a cache only for this instance.
     * @param useInstanceCache if true, setup instance cache
     * @param allowDraft if true, allow draft spec loading
     */
    public SpecToolRI(boolean useInstanceCache, boolean allowDraft) {
        instanceCache_ = useInstanceCache ? new ProxyIfaceCacheRI(GLOBAL_CACHE) : GLOBAL_CACHE;
        specSubTrees_ = allowDraft ? List.of("final", "draft") : List.of("final");
    }

    /**
     * {@inheritDoc}
     */
    public IfaceCache globalCache() {
        return GLOBAL_CACHE;
    }

    /**
     * {@inheritDoc}
     */
    public IfaceCache instanceCache() {
        return instanceCache_;
    }

    /**
     * {@inheritDoc}
     */
    public List<URI> specDirs() {
        return specDirsView_;
    }

    /**
     * {@inheritDoc}
     */
    public void setSpecDirs(List<URI> specDirs) {
        LOGGER.fine("New specDirs");
        for (var specDir : specDirs) {
            LOGGER.fine(MessageFormat.format(".. adding specDir: ''{0}''", specDir));
        }

        specDirs_.clear();
        specDirs_.addAll(specDirs);
    }

    /**
     * {@inheritDoc}
     */
    public void addSpecDir(URI specDir) {
        LOGGER.fine(MessageFormat.format("Adding specDir: ''{0}''", specDir));
        specDirs_.add(specDir);
    }

    /**
     * {@inheritDoc}
     */
    public void setSchemeProvider(String scheme, SchemeProvider provider) {
        LOGGER.fine(MessageFormat.format("Adding scheme provider: ''{0}''", scheme));
        schemeProviders_.put(scheme, provider);
    }

    /**
     * Add default "jar" scheme provider.
     * @hidden
     */
    public void addJarProvider() {
        setSchemeProvider("jar", (uri) -> {
            // TODO
            return Optional.empty();
        });
    }

    /**
     * Add default "file" scheme provider.
     */
    public void addFileProvider() {
        setSchemeProvider("file", (uri) -> {
            try {
                // FTN3 requires UTF-8 encoding
                var data = Files.readAllBytes(Paths.get(uri));
                return Optional.of(new String(data, StandardCharsets.UTF_8));
            } catch (Throwable ex) {
                LOGGER.log(Level.FINE, MessageFormat.format("Failed to retrieve ''{0}''", uri), ex);
                return Optional.empty();
            }
        });
    }

    /** Default connection timeout in seconds */
    public static final int DEFAULT_HTTP_CONN_TIMEOUT = 10;

    /** Default request timeout in seconds */
    public static final int DEFAULT_HTTP_REQ_TIMEOUT = 15;

    /**
     * Add default "http" and "https" scheme provider.
     */
    public void addHttpProvider() {
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(DEFAULT_HTTP_CONN_TIMEOUT))
                // Require up to date URLs
                .followRedirects(HttpClient.Redirect.NEVER)
                // Predictable behavior with internal repositories
                .version(HttpClient.Version.HTTP_1_1)
                .build();
        addHttpProvider(httpClient);
    }

    /**
     * Add "http" and "https" scheme provider with custom HttpClient.
     *
     * @param httpClient custom client instace.
     * @hidden
     */
    void addHttpProvider(final HttpClient httpClient) {
        SchemeProvider prov = (URI uri) -> {
            var req = HttpRequest.newBuilder()
                    .GET()
                    .setHeader("User-Agent", MessageFormat.format("FutoIn SpecToolRI/ftn3{0}", IfaceSpec.FTN3_VER))
                    .setHeader("Accept", "application/json")
                    .uri(uri)
                    .timeout(Duration.ofSeconds(DEFAULT_HTTP_REQ_TIMEOUT))
                    .build();

            try {
                var rsp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                switch (rsp.statusCode()) {
                    case 200:
                        return Optional.of(rsp.body());
                    case 404:
                        return Optional.empty();
                    default:
                        LOGGER.log(
                                Level.WARNING,
                                MessageFormat.format(
                                        "Failed to retrieve ''{0}'' code: ''{1}''", uri, rsp.statusCode()));
                        return Optional.empty();
                }
            } catch (Throwable ex) {
                LOGGER.log(Level.WARNING, MessageFormat.format("Failed to retrieve ''{0}''", uri), ex);
                return Optional.empty();
            }
        };

        setSchemeProvider("http", prov);
        setSchemeProvider("https", prov);
    }

    /**
     * Attempt retrieving spec file according to FTN3 repository scheme.
     *
     * @param specDir Repository URI
     * @param fileName spec filename
     * @return Raw JSON or null
     * @hidden
     */
    private String retrieveSpec(URI specDir, String fileName) {
        for (var tree : specSubTrees_) {
            var fullPath = specDir.resolve(MessageFormat.format("{0}/meta/{1}", tree, fileName));
            var scheme = fullPath.getScheme();
            if (scheme == null) {
                throw new IllegalStateException(MessageFormat.format("Missing scheme for specdir ''{0}''", specDir));
            }
            var provider = schemeProviders_.get(scheme);

            if (provider == null) {
                throw new IllegalStateException(MessageFormat.format("No scheme provider for ''{0}''", scheme));
            }

            LOGGER.fine(MessageFormat.format("Attempting to load: ''{0}''", fullPath));
            var res = provider.retrieve(fullPath);

            if (res.isPresent()) {
                return res.get();
            }
        }

        return null;
    }

    /**
     * {@inheritDoc}
     */
    public Optional<IfaceSpec> loadIface(
            String ifaceVer, List<URI> specDirs, IfaceCache cache, Consumer<List<String>> onErrors) {
        var spec = cache.get(ifaceVer);

        if (spec.isPresent()) {
            return spec;
        }

        // A light filter for possible injections
        var m = Pattern.compile(IfaceSpec.RE_IFACEVER).matcher(ifaceVer);

        if (!m.matches()) {
            throw new IllegalStateException(MessageFormat.format("Invalid ifacever: {0}", ifaceVer));
        }

        var iface = m.group("iface");
        var version = m.group("ver");

        // See FTN3: 2.5. Interface repositories
        // ---
        var fileName = MessageFormat.format("{0}-{1}-iface.json", iface, version);
        String rawJson = null;

        LOGGER.fine(MessageFormat.format("Searching spec: ''{0}''", fileName));

        for (var specDir : specDirs) {
            rawJson = retrieveSpec(specDir, fileName);

            if (rawJson != null) {
                break;
            }
        }

        if (rawJson == null) {
            var errMsg = MessageFormat.format("Failed to load spec: ''{0}''", ifaceVer);
            LOGGER.fine(errMsg);
            onErrors.accept(List.of(errMsg));
            return Optional.empty();
        }

        var parser = new SpecParserRI(
                jsonFactory_, (ifacever, onLoaderErrors) -> loadIface(ifacever, specDirs, cache, onLoaderErrors));
        spec = parser.parse(rawJson, onErrors);

        spec.ifPresent((s) -> cache.store(s));

        return spec;
    }
}
