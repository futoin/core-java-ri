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

/** FutoIn Core SpecTools Reference Implementation for Java */
@SuppressWarnings({"requires-automatic", "opens"})
module org.futoin.ri.spectools {
    exports org.futoin.ri.spectools;

    requires transitive org.futoin.api;
    requires tools.jackson.core;
    requires tools.jackson.databind;
    requires tools.jackson.dataformat.yaml;
    requires com.networknt.schema;
    requires org.commonmark;
    requires gg.jte;
    requires gg.jte.runtime;
    requires java.net.http;
    requires java.logging;

    opens org.futoin.ri.spectools.tpl;

    provides org.futoin.api.spec.SpecTool with
            org.futoin.ri.spectools.SpecToolRI;
}
