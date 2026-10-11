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
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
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
        public IfaceSpec get(String ifaceVer) {
            return map_.get(ifaceVer);
        }

        /**
         * {@inheritDoc}
         */
        public void store(IfaceSpec ifaceSpec) {
            var ifacever = MessageFormat.format("{0}:{1}", ifaceSpec.iface(), ifaceSpec.version());
            map_.putIfAbsent(ifacever, ifaceSpec);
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
        public IfaceSpec get(String ifaceVer) {
            var res = super.get(ifaceVer);

            if (res == null) {
                res = upstream_.get(ifaceVer);
            }

            return res;
        }
    }

    /** Global iface cache */
    private static final IfaceCacheRI GLOBAL_CACHE = new IfaceCacheRI();

    /** Concurrent spec search paths */
    private final List<URI> specDirs_ = new CopyOnWriteArrayList<>();

    /** Read-only concurrent view for search paths */
    private final List<URI> specDirsView_ = Collections.unmodifiableList(specDirs_);

    /** Foreign JSON helpers */
    private final JsonFactory jsonFactory_ =
            JsonFactory.builder().recyclerPool(JsonRecyclerPools.nonRecyclingPool()).build();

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
    public IfaceSpec loadIface(
            String ifaceVer,
            List<URI> specDirs,
            IfaceCache cache,
            List<ValidationError> outErrors) {
        // TODO:
        var rawJson = "{}";

        var parser =
                new SpecParserRI(
                        jsonFactory_,
                        (ifacever, outLoaderErrors) ->
                                loadIface(ifacever, specDirs, cache, outLoaderErrors));
        var spec = parser.parse(rawJson, outErrors);

        if (spec != null) {
            cache.store(spec);
        }

        return spec;
    }
}
