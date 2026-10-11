/*
 * Copyright 2026 FutoIn Project (https://futoin.org)
 * Copyright 2026 Andrey Galkin <andrey@futoin.org>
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
import java.text.MessageFormat;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.regex.Pattern;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.SpecTool;
import org.futoin.api.spec.ValidationError;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.util.JsonRecyclerPools;

/**
 * SpecTool reference implementation for Java technology
 */
public final class SpecToolRI implements SpecTool {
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

    /** Concurrent spec search paths */
    private final List<URI> specDirs_ = new CopyOnWriteArrayList<>();

    /** Read-only concurrent view for search paths */
    private final List<URI> specDirsView_ = Collections.unmodifiableList(specDirs_);

    /** Scheme providers */
    private final ConcurrentHashMap<String, SchemeProvider> schemeProviders_ = new ConcurrentHashMap<>();

    /** Foreign JSON helpers */
    private final JsonFactory jsonFactory_ = JsonFactory.builder()
            .recyclerPool(JsonRecyclerPools.nonRecyclingPool())
            .build();

    /**
     * C-tor
     * @hidden
     */
    public SpecToolRI() {}

    /**
     * {@inheritDoc}
     */
    public IfaceCache globalCache() {
        return GLOBAL_CACHE;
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
        specDirs_.clear();
        specDirs_.addAll(specDirs);
    }

    /**
     * {@inheritDoc}
     */
    public void addSpecDir(URI specDir) {
        specDirs_.add(specDir);
    }

    /**
     * {@inheritDoc}
     */
    public void setSchemeProvider(String scheme, SchemeProvider provider) {
        schemeProviders_.put(scheme, provider);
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
        for (var tree : new String[] {"final", "draft"}) {
            var fullPath = specDir.resolve(MessageFormat.format("{0}/meta/{1}", tree, fileName));
            var scheme = fullPath.getScheme();
            var provider = schemeProviders_.get(scheme);

            if (provider == null) {
                throw new IllegalStateException(MessageFormat.format("No scheme provider for {0}", scheme));
            }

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
            String ifaceVer, List<URI> specDirs, IfaceCache cache, List<ValidationError> outErrors) {
        var spec = cache.get(ifaceVer);

        if (spec != null) {
            return spec;
        }

        // A light filter for possible injections
        var m = Pattern.compile(IfaceSpec.RE_IFACEVER).matcher(ifaceVer);

        if (!m.matches()) {
            throw new IllegalStateException(MessageFormat.format("Invalid ifacever: {0}", ifaceVer));
        }

        var iface = m.group(1);
        var version = m.group(2);

        // See FTN3: 2.5. Interface repositories
        // ---
        var fileName = MessageFormat.format("{0}-{1}-iface.json", iface, version);
        String rawJson = null;

        for (var specDir : specDirs) {
            rawJson = retrieveSpec(specDir, fileName);

            if (rawJson != null) {
                break;
            }
        }

        if (rawJson == null) {
            return null;
        }

        var parser = new SpecParserRI(
                jsonFactory_, (ifacever, outLoaderErrors) -> loadIface(ifacever, specDirs, cache, outLoaderErrors));
        spec = parser.parse(rawJson, outErrors);

        spec.ifPresent((s) -> cache.store(s));

        return spec;
    }
}
