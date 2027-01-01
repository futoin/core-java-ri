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

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.TransitSpec;

/**
 * IfaceSpec Reference Implementation
 * @param ifacever see IfaceSpec.ifacever()
 * @param iface see IfaceSpec.iface()
 * @param version see IfaceSpec.version()
 * @param ftn3rev see IfaceSpec.ftn3rev()
 * @param types see IfaceSpec.types()
 * @param funcs see IfaceSpec.funcs()
 * @param desc see IfaceSpec.desc()
 * @param inherit see IfaceSpec.inherit()
 * @param imports see IfaceSpec.imports()
 * @param requires see IfaceSpec.requires()
 * @param sig see IfaceSpec.sig()
 */
public final record IfaceSpecRI(
        String ifacever,
        String iface,
        IfaceSpec.Version version,
        Optional<IfaceSpec.Version> ftn3rev,
        Optional<Map<String, IfaceSpec.Type>> types,
        Optional<Map<String, IfaceSpec.Func>> funcs,
        Optional<String> desc,
        Optional<IfaceSpec> inherit,
        Optional<List<IfaceSpec>> imports,
        Optional<Set<String>> requires,
        Optional<String> sig)
        implements IfaceSpec {

    /**
     * Version representation
     * @param text original text
     * @param major major semantic part
     * @param minor minor semantic part
     */
    public static final record Version(String text, int major, int minor) implements IfaceSpec.Version {}

    /**
     * IfaceSpec.Type Reference Implementation
     * @param ifacever see IfaceSpec.IfaceContext.ifacever()
     * @param itemName see IfaceSpec.IfaceContext.name()
     * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
     * @param type see IfaceSpec.Type.type()
     * @param min see IfaceSpec.Type.min()
     * @param max see IfaceSpec.Type.max()
     * @param storageClass see IfaceSpec.Type.storageClass()
     * @param minlen see IfaceSpec.Type.minlen()
     * @param maxlen see IfaceSpec.Type.maxlen()
     * @param regex see IfaceSpec.Type.regex()
     * @param samples see IfaceSpec.Type.samples()
     * @param keytype see IfaceSpec.Type.keytype()
     * @param elemtype see IfaceSpec.Type.elemtype()
     * @param fields see IfaceSpec.Type.fields()
     * @param items see IfaceSpec.Type.items()
     * @param desc see IfaceSpec.Type.desc()
     * @param variation see IfaceSpec.Type.variation()
     * @param mergedTypes merged types for reference implementation only.
     */
    public static final record Type(
            String ifacever,
            String itemName,
            int itemOrder,
            Optional<IfaceSpec.Type> type,
            Optional<Number> min,
            Optional<Number> max,
            Optional<TransitSpec.StorageClass> storageClass,
            Optional<Integer> minlen,
            Optional<Integer> maxlen,
            Optional<String> regex,
            Optional<Set<String>> samples,
            Optional<IfaceSpec.Type> keytype,
            Optional<IfaceSpec.Type> elemtype,
            Optional<Map<String, IfaceSpec.Type.Field>> fields,
            Optional<List<TransitSpec.Value>> items,
            Optional<String> desc,
            Optional<List<IfaceSpec.Type>> variation,
            Optional<List<IfaceSpecRI.Type>> mergedTypes)
            implements IfaceSpec.Type {

        /**
         * A helper for temporary named type
         * @param name Type name
         * @hidden
         */
        Type(String name) {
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
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty());
        }

        /**
         * A helper for temporary variation type
         * @param variation A type variation
         * @param mergedTypes merged type variation
         * @hidden
         */
        Type(List<IfaceSpec.Type> variation, List<IfaceSpecRI.Type> mergedTypes) {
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
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(variation),
                    Optional.ofNullable(mergedTypes));
        }

        /**
         * A helper for builtin types
         * @param ifacever Builtin iface
         * @param name Type name
         * @hidden
         */
        Type(String ifacever, String name) {
            this(
                    ifacever,
                    name,
                    -1,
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
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty());
        }

        /**
         * A helper for builtin types with storage spec
         * @param ifacever Builtin iface
         * @param name Type name
         * @param storageClass Storage class info
         * @hidden
         */
        Type(String ifacever, String name, TransitSpec.StorageClass storageClass) {
            this(
                    ifacever,
                    name,
                    -1,
                    Optional.empty(),
                    Optional.empty(),
                    Optional.empty(),
                    Optional.of(storageClass),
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
         * IfaceSpec.Type.Field Reference Implementation
         * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
         * @param type see IfaceSpec.Type.Field.type()
         * @param optional see IfaceSpec.Type.Field.optional()
         * @param desc see IfaceSpec.Type.Field.desc()
         */
        public static final record Field(int itemOrder, IfaceSpec.Type type, boolean optional, Optional<String> desc)
                implements IfaceSpec.Type.Field {
            /**
             * {@inheritDoc}
             */
            public boolean validate(TransitSpec.Value value, Consumer<List<String>> onErrors) {
                return false;
            }
        }

        /**
         * {@inheritDoc}
         */
        public boolean validate(TransitSpec.Value value, Consumer<List<String>> onErrors) {
            return false;
        }

        /** Builtin "any" type instance */
        public static final Type TypeAny = new Type(BUILTIN_IFACEVER, TYPE_any);

        /** Builtin "boolean" type instance */
        public static final Type TypeBoolean = new Type(BUILTIN_IFACEVER, TYPE_boolean);

        /** Builtin "integer" type instance */
        public static final Type TypeInteger = new Type(
                BUILTIN_IFACEVER, TYPE_integer, StorageClassRI.getStorageClass(TransitSpec.StorageClass.CLASS_int32));

        /** Builtin "number" type instance */
        public static final Type TypeNumber = new Type(
                BUILTIN_IFACEVER, TYPE_number, StorageClassRI.getStorageClass(TransitSpec.StorageClass.CLASS_float32));

        /** Builtin "decimal" type instance */
        public static final Type TypeDecimal = new Type(BUILTIN_IFACEVER, TYPE_decimal);

        /** Builtin "string" type instance */
        public static final Type TypeString = new Type(BUILTIN_IFACEVER, TYPE_string);

        /** Builtin "map" type instance */
        public static final Type TypeMap = new Type(BUILTIN_IFACEVER, TYPE_map);

        /** Builtin "array" type instance */
        public static final Type TypeArray = new Type(BUILTIN_IFACEVER, TYPE_array);

        /** Builtin "enum" type instance */
        public static final Type TypeEnum = new Type(
                BUILTIN_IFACEVER, TYPE_enum, StorageClassRI.getStorageClass(TransitSpec.StorageClass.CLASS_value));

        /** Builtin "set" type instance */
        public static final Type TypeSet = new Type(
                BUILTIN_IFACEVER, TYPE_set, StorageClassRI.getStorageClass(TransitSpec.StorageClass.CLASS_value));

        /** Builtin "data" type instance */
        public static final Type TypeData = new Type(BUILTIN_IFACEVER, TYPE_data);

        /** Builtin "datetime" type instance */
        public static final Type TypeDatetime = new Type(BUILTIN_IFACEVER, TYPE_datetime);

        /**
         * Get Built-in type by name.
         * @param typeName type name.
         * @return Global instance or null for custom types.
         */
        public static Type mapBuiltinType(String typeName) {
            switch (typeName) {
                case TYPE_any:
                    return TypeAny;
                case TYPE_boolean:
                    return TypeBoolean;
                case TYPE_integer:
                    return TypeInteger;
                case TYPE_number:
                    return TypeNumber;
                case TYPE_decimal:
                    return TypeDecimal;
                case TYPE_string:
                    return TypeString;
                case TYPE_map:
                    return TypeMap;
                case TYPE_array:
                    return TypeArray;
                case TYPE_enum:
                    return TypeEnum;
                case TYPE_set:
                    return TypeSet;
                case TYPE_data:
                    return TypeData;
                case TYPE_datetime:
                    return TypeDatetime;
                default:
                    return null;
            }
        }
    }

    /**
     * IfaceSpec.Func Reference Implementation
     * @param ifacever see IfaceSpec.IfaceContext.ifacever()
     * @param itemName see IfaceSpec.IfaceContext.name()
     * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
     * @param params see IfaceSpec.OrderedItem.params()
     * @param resultVars see IfaceSpec.OrderedItem.resultVars()
     * @param result see IfaceSpec.OrderedItem.result()
     * @param rawupload see IfaceSpec.OrderedItem.rawupload()
     * @param rawresult see IfaceSpec.OrderedItem.rawresult()
     * @param throwsList see IfaceSpec.OrderedItem.throwsList()
     * @param heavy see IfaceSpec.OrderedItem.heavy()
     * @param maxreqsize see IfaceSpec.OrderedItem.maxreqsize()
     * @param maxrspsize see IfaceSpec.OrderedItem.maxrspsize()
     * @param seclvl see IfaceSpec.OrderedItem.seclvl()
     * @param desc see IfaceSpec.OrderedItem.desc()
     * @param isEvent see IfaceSpec.OrderedItem.isEvent()
     */
    public static final record Func(
            String ifacever,
            String itemName,
            int itemOrder,
            Optional<Map<String, IfaceSpec.Func.Param>> params,
            Optional<Map<String, IfaceSpec.Func.Result>> resultVars,
            Optional<IfaceSpec.Func.Result> result,
            boolean rawupload,
            boolean rawresult,
            Optional<Set<String>> throwsList,
            boolean heavy,
            Optional<Integer> maxreqsize,
            Optional<Integer> maxrspsize,
            Optional<String> seclvl,
            Optional<String> desc,
            boolean isEvent)
            implements IfaceSpec.Func {
        /**
         * IfaceSpec.Func.Param Reference Implementation
         * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
         * @param type see IfaceSpec.Func.Param.type()
         * @param defaultValue see IfaceSpec.Func.Param.defaultValue()
         * @param desc see IfaceSpec.Func.Param.desc()
         */
        public static final record Param(
                int itemOrder, IfaceSpec.Type type, Optional<TransitSpec.Value> defaultValue, Optional<String> desc)
                implements IfaceSpec.Func.Param {
            /**
             * {@inheritDoc}
             */
            public boolean validate(TransitSpec.Value value, Consumer<List<String>> onErrors) {
                return false;
            }
        }

        /**
         * IfaceSpec.Func.Result Reference Implementation
         * @param itemOrder see IfaceSpec.OrderedItem.itemOrder()
         * @param type see IfaceSpec.Func.Result.type()
         * @param desc see IfaceSpec.Func.Result.desc()
         */
        public static final record Result(int itemOrder, IfaceSpec.Type type, Optional<String> desc)
                implements IfaceSpec.Func.Result {
            /**
             * {@inheritDoc}
             */
            public boolean validate(TransitSpec.Value value, Consumer<List<String>> onErrors) {
                return false;
            }
        }

        /**
         * {@inheritDoc}
         */
        public boolean validate(TransitSpec.Request request, Consumer<List<String>> onErrors) {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        public boolean validate(TransitSpec.Response response, Consumer<List<String>> onErrors) {
            return false;
        }
    }

    /**
     * {@inheritDoc}
     */
    public <T> T traverse(Function<IfaceSpec, T> callback) {
        Supplier<T> importsTraverse = () -> imports()
                .map(imps -> imps.stream()
                        .map(imp -> imp.traverse(callback))
                        .filter(r -> (r != null))
                        .findFirst()
                        .orElse(null))
                .orElse(null);
        return Optional.ofNullable(callback.apply(this))
                .orElseGet(() -> inherit().map(inh -> inh.traverse(callback)).orElseGet(importsTraverse));
    }

    /**
     * {@inheritDoc}
     */
    public Optional<IfaceSpec.Type> lookupType(String typeName) {
        var builtinType = Type.mapBuiltinType(typeName);

        if (builtinType != null) {
            return Optional.of(builtinType);
        }

        return Optional.ofNullable(this.<IfaceSpec.Type>traverse(
                (spec) -> spec.types().map(types -> types.get(typeName)).orElse(null)));
    }

    /**
     * {@inheritDoc}
     */
    public Optional<IfaceSpec.Func> lookupFunc(String funcName) {
        return Optional.ofNullable(this.<IfaceSpec.Func>traverse(
                (spec) -> spec.funcs().map(funcs -> funcs.get(funcName)).orElse(null)));
    }
}
