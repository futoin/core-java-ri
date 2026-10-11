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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.TransitSpec;
import org.futoin.api.spec.ValidationError;

/**
 * IfaceSpec Reference Implementation
 * @param iface see IfaceSpec.iface()
 * @param version see IfaceSpec.version()
 * @param ftn3rev see IfaceSpec.ftn3rev()
 * @param types see IfaceSpec.types()
 * @param funcs see IfaceSpec.funcs()
 * @param desc see IfaceSpec.desc()
 * @param inherit see IfaceSpec.inherit()
 * @param imports see IfaceSpec.imports()
 * @param requires see IfaceSpec.requires()
 */
public final record IfaceSpecRI(
        String iface,
        IfaceSpec.Version version,
        Optional<IfaceSpec.Version> ftn3rev,
        Optional<Map<String, IfaceSpec.Type>> types,
        Optional<Map<String, IfaceSpec.Func>> funcs,
        Optional<String> desc,
        Optional<IfaceSpec> inherit,
        Optional<List<IfaceSpec>> imports,
        Optional<Set<String>> requires)
        implements IfaceSpec {

    /**
     * Version representation
     * @param text original text
     * @param major major semantic part
     * @param minor minor semantic part
     */
    public static final record Version(String text, int major, int minor)
            implements IfaceSpec.Version {}

    /**
     * IfaceSpec.Type Reference Implementation
     * @param ifacever see IfaceSpec.IfaceContext.ifacever()
     * @param itemName see IfaceSpec.IfaceContext.name()
     * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
     * @param type see IfaceSpec.Type.type()
     * @param min see IfaceSpec.Type.min()
     * @param max see IfaceSpec.Type.max()
     * @param minlen see IfaceSpec.Type.minlen()
     * @param maxlen see IfaceSpec.Type.maxlen()
     * @param regex see IfaceSpec.Type.regex()
     * @param elemtype see IfaceSpec.Type.elemtype()
     * @param fields see IfaceSpec.Type.fields()
     * @param items see IfaceSpec.Type.items()
     * @param desc see IfaceSpec.Type.desc()
     * @param variation see IfaceSpec.Type.variation()
     */
    public static final record Type(
            String ifacever,
            String itemName,
            int itemOrder,
            Optional<IfaceSpec.Type> type,
            Optional<Number> min,
            Optional<Number> max,
            Optional<Integer> minlen,
            Optional<Integer> maxlen,
            Optional<String> regex,
            Optional<IfaceSpec.Type> elemtype,
            Optional<Map<String, IfaceSpec.Type.Field>> fields,
            Optional<List<TransitSpec.Value>> items,
            Optional<String> desc,
            Optional<List<IfaceSpec.Type>> variation)
            implements IfaceSpec.Type {

        /**
         * A helper for temporary named type
         * @param name Type name
         * @hidden
         */
        public Type(String name) {
            this(
                    null,
                    name,
                    0,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty());
        }

        /**
         * A helper for temporary variation type
         * @param variation A type variation
         * @hidden
         */
        public Type(List<IfaceSpec.Type> variation) {
            this(
                    null,
                    null,
                    0,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(variation));
        }

        /**
         * IfaceSpec.Type.Field Reference Implementation
         * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
         * @param type see IfaceSpec.Type.Field.type()
         * @param optional see IfaceSpec.Type.Field.optional()
         * @param desc see IfaceSpec.Type.Field.desc()
         */
        public static final record Field(
                int itemOrder, Type type, boolean optional, Optional<String> desc)
                implements IfaceSpec.Type.Field {
            public boolean validate(TransitSpec.Value value, List<ValidationError> outErrors) {
                return false;
            }
        }

        /**
         * {@inheritDoc}
         */
        public boolean validate(TransitSpec.Value value, List<ValidationError> outErrors) {
            return false;
        }
    }

    /**
     * IfaceSpec.Func Reference Implementation
     * @param ifacever see IfaceSpec.IfaceContext.ifacever()
     * @param itemName see IfaceSpec.IfaceContext.name()
     * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
     * @param params see IfaceSpec.OrderedItem.params()
     * @param results see IfaceSpec.OrderedItem.results()
     * @param result see IfaceSpec.OrderedItem.result()
     * @param rawupload see IfaceSpec.OrderedItem.rawupload()
     * @param rawresult see IfaceSpec.OrderedItem.rawresult()
     * @param throwsList see IfaceSpec.OrderedItem.throwsList()
     * @param heavy see IfaceSpec.OrderedItem.heavy()
     * @param maxreqsize see IfaceSpec.OrderedItem.maxreqsize()
     * @param maxrspsize see IfaceSpec.OrderedItem.maxrspsize()
     * @param seclvl see IfaceSpec.OrderedItem.seclvl()
     * @param desc see IfaceSpec.OrderedItem.desc()
     */
    public static final record Func(
            String ifacever,
            String itemName,
            int itemOrder,
            Optional<Map<String, IfaceSpec.Func.Param>> params,
            Optional<Map<String, IfaceSpec.Func.Result>> results,
            Optional<IfaceSpec.Func.Result> result,
            boolean rawupload,
            boolean rawresult,
            Optional<Set<String>> throwsList,
            boolean heavy,
            Optional<Integer> maxreqsize,
            Optional<Integer> maxrspsize,
            Optional<String> seclvl,
            Optional<String> desc)
            implements IfaceSpec.Func {
        /**
         * IfaceSpec.Func.Param Reference Implementation
         * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
         * @param type see IfaceSpec.Func.Param.type()
         * @param defaultValue see IfaceSpec.Func.Param.defaultValue()
         * @param desc see IfaceSpec.Func.Param.desc()
         */
        public static final record Param(
                int itemOrder,
                Type type,
                Optional<TransitSpec.Value> defaultValue,
                Optional<String> desc)
                implements IfaceSpec.Func.Param {
            /**
             * {@inheritDoc}
             */
            public boolean validate(TransitSpec.Value value, List<ValidationError> outErrors) {
                return false;
            }
        }

        /**
         * IfaceSpec.Func.Result Reference Implementation
         * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
         * @param type see IfaceSpec.Func.Result.type()
         * @param desc see IfaceSpec.Func.Result.desc()
         */
        public static final record Result(int itemOrder, Type type, Optional<String> desc)
                implements IfaceSpec.Func.Result {
            /**
             * {@inheritDoc}
             */
            public boolean validate(TransitSpec.Value value, List<ValidationError> outErrors) {
                return false;
            }
        }

        /**
         * {@inheritDoc}
         */
        public boolean validate(TransitSpec.Request request, List<ValidationError> outErrors) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        public boolean validate(TransitSpec.Response response, List<ValidationError> outErrors) {
            return false;
        }
    }
}
