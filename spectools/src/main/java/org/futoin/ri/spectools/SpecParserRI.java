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

import java.io.CharArrayWriter;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.MessageFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.futoin.api.Error;
import org.futoin.api.spec.DateTime;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.SpecParser;
import org.futoin.api.spec.TransitSpec;
import org.futoin.api.spec.ValidationError;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.ObjectReadContext;
import tools.jackson.core.ObjectWriteContext;
import tools.jackson.core.PrettyPrinter;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.StreamWriteFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.JsonRecyclerPools;

/**
 * Standalone spec parser and builder
 */
public final class SpecParserRI implements SpecParser {
    /**
     * Holder for temporary Number in string representation
     */
    private abstract static class StringNumberHolder extends Number {
        /**
         * Make linter happy.
         *
         * @serial exclude
         */
        private static final long serialVersionUID = 1L;

        /** C-tor */
        protected StringNumberHolder() {}

        /**
         * Return the canonical FTN3 number constraint representation.
         * @return string representation.
         */
        @Override
        public abstract String toString();

        /**
         * {@InheritDoc}
         */
        @Override
        public double doubleValue() {
            throw new IllegalStateException();
        }

        /**
         * {@InheritDoc}
         */
        @Override
        public float floatValue() {
            throw new IllegalStateException();
        }

        /**
         * {@InheritDoc}
         */
        @Override
        public int intValue() {
            throw new IllegalStateException();
        }

        /**
         * {@InheritDoc}
         */
        @Override
        public long longValue() {
            throw new IllegalStateException();
        }
    }

    // ---
    /** Jackson factory */
    private final JsonFactory jsonFactory;

    /** loader callback */
    private final Loader loader;

    /** output errors */
    private List<String> outErrors;

    /** error context */
    private final ArrayDeque<String> context = new ArrayDeque<>();

    // ---
    /** iface name regex */
    private final Pattern ifaceRe = Pattern.compile(IfaceSpec.RE_IFACE);

    /** version regex */
    private final Pattern verRe = Pattern.compile(IfaceSpec.RE_VER);

    /** ty[e] name regex */
    private final Pattern typeRe = Pattern.compile(IfaceSpec.RE_TYPE);

    /** func name regex */
    private final Pattern funcRe = Pattern.compile(IfaceSpec.RE_FUNC);

    /** event name regex */
    private final Pattern eventRe = Pattern.compile(IfaceSpec.RE_EVENT);

    /** param name regex */
    private final Pattern paramRe = Pattern.compile(IfaceSpec.RE_PARAM);

    /** message size regex */
    private final Pattern sizeRe = Pattern.compile(IfaceSpec.RE_SIZE);

    // ---
    /** current parser */
    private JsonParser parser;

    /** current token */
    private JsonToken token;

    /**
     * Create JsonFactory for internal use
     * @return configured JSON factory
     * @hidden
     */
    static JsonFactory createJsonFactory() {
        return JsonFactory.builder()
                .recyclerPool(JsonRecyclerPools.nonRecyclingPool())
                .enable(StreamReadFeature.INCLUDE_SOURCE_IN_LOCATION)
                .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .enable(StreamWriteFeature.WRITE_BIGDECIMAL_AS_PLAIN)
                .build();
    }

    /**
     * Get object write context with pretty-printing configuration.
     * @param prettyPrint enable pretty printing
     * @return the context for JsonGenerator
     * @hidden
     */
    static ObjectWriteContext getObjectWriteContext(boolean prettyPrint) {
        if (!prettyPrint) {
            return ObjectWriteContext.empty();
        }

        return new ObjectWriteContext.Base() {
            @Override
            public PrettyPrinter getPrettyPrinter() {
                var indenter = new DefaultIndenter()/*.withIndent("    ")*/;
                return new DefaultPrettyPrinter().withArrayIndenter(indenter).withObjectIndenter(indenter);
            }

            @Override
            public boolean hasPrettyPrinter() {
                return true;
            }
        };
    }

    /**
     * Create a standalone specs parser. The instance can be re-used.
     * @param loader callback for dependency loading
     */
    public SpecParserRI(Loader loader) {
        this(createJsonFactory(), loader);
    }

    /**
     * Create a standalone specs parser. The instance can be re-used.
     * @param jsonFactory reusable instance
     * @param loader callback for dependency loading
     * @hidden
     */
    SpecParserRI(JsonFactory jsonFactory, Loader loader) {
        this.jsonFactory = jsonFactory;
        this.loader = loader;
    }

    /**
     * Prepare the parser for new operation
     */
    private void reset() {
        outErrors = new ArrayList<>();
        context.clear();
        context.add("spec");
    }

    /**
     * {@inheritDoc}
     */
    public Optional<IfaceSpec> parse(String rawJson, Consumer<List<String>> onErrors) {
        reset();

        // This is intentionally implemented as low level parsing to fine control
        // FTN3 specification features as direct code, but not other obscure way,

        String iface = null;
        IfaceSpec.Version version = null;
        IfaceSpec.Version ftn3rev = null;
        Map<String, IfaceSpec.Type> types = null;
        Map<String, IfaceSpec.Func> funcs = null;
        String desc = null;
        IfaceSpec inherit = null;
        List<IfaceSpec> imports = null;
        Set<String> requires = null;
        String sig = null;

        try (var currentParser = jsonFactory.createParser(ObjectReadContext.empty(), rawJson)) {
            parser = currentParser;

            token = parser.nextToken();
            assertToken(JsonToken.START_OBJECT, "missing start");

            for (var section = parser.nextName(); section != null; section = parser.nextName()) {
                token = parser.nextToken();

                switch (section) {
                    case "iface":
                        iface = parseStringProp(section);
                        if (iface != null && !ifaceRe.matcher(iface).matches()) {
                            addError("invalid iface name: ''{0}''", iface);
                        }
                        break;
                    case "version":
                        version = parseVersion(section);
                        break;
                    case "ftn3rev":
                        ftn3rev = parseVersion(section);
                        break;
                    case "types":
                        if (checkToken(JsonToken.START_OBJECT, "''{0}'' is not object", section)) {
                            types = parseTypes();
                        } else {
                            parser.skipChildren();
                        }
                        break;
                    case "events":
                    case "funcs":
                        if (checkToken(JsonToken.START_OBJECT, "''{0}'' is not object", section)) {
                            funcs = parseFuncs(funcs, section.equals("events"));
                        } else {
                            parser.skipChildren();
                        }
                        break;
                    case "desc":
                        desc = parseStringProp(section);
                        break;
                    case "inherit":
                        {
                            var inheritStr = parseStringProp(section);
                            if (inheritStr != null) {
                                inherit = loadDependency(inheritStr);

                                if (inherit == null) {
                                    addError("Failed to load spec parent:''{0}''", inheritStr);
                                }
                            }
                        }
                        break;
                    case "imports":
                        if (checkToken(JsonToken.START_ARRAY, "''{0}'' is not array", section)) {
                            imports = new ArrayList<>();
                            var failedLoad = false;
                            for (token = parser.nextToken(); token != JsonToken.END_ARRAY; token = parser.nextToken()) {
                                var importStr = parseStringItem(section);

                                if (importStr != null) {
                                    var importFace = loadDependency(importStr);

                                    if (importFace == null) {
                                        addError("Failed to load spec import:''{0}''", importStr);
                                        failedLoad = true;
                                    } else {
                                        imports.add(importFace);
                                    }
                                }
                            }

                            if (imports.isEmpty() && !failedLoad) {
                                addError("prop ''{0}'' is empty", section);
                            }
                        } else {
                            parser.skipChildren();
                        }
                        break;
                    case "requires":
                        if (checkToken(JsonToken.START_ARRAY, "''{0}'' is not array", section)) {
                            requires = new LinkedHashSet<>();

                            for (token = parser.nextToken(); token != JsonToken.END_ARRAY; token = parser.nextToken()) {

                                var requiresStr = parseStringItem(section);

                                if (requiresStr != null && !requires.add(requiresStr)) {
                                    addError("duplicate ''requires'' item: ''{0}''", requiresStr);
                                }
                            }

                            if (requires.isEmpty()) {
                                addError("prop ''{0}'' is empty", section);
                            }
                        } else {
                            parser.skipChildren();
                        }
                        break;
                    case "sig":
                        sig = parseStringProp(section);
                        break;
                    default:
                        addError("unknown FTN3 spec section: ''{0}''", section);
                        parser.skipChildren();
                }
            }

            token = parser.currentToken();
            checkToken(JsonToken.END_OBJECT, "missing end");

            if (!outErrors.isEmpty()) {
                return Optional.empty();
            }

            var ifacever = MessageFormat.format("{0}:{1}", iface, version.text());
            var spec = new IfaceSpecRI(
                    ifacever,
                    iface,
                    version,
                    Optional.ofNullable(ftn3rev),
                    Optional.ofNullable(types),
                    Optional.ofNullable(funcs),
                    Optional.ofNullable(desc),
                    Optional.ofNullable(inherit),
                    Optional.ofNullable(imports),
                    Optional.ofNullable(requires),
                    Optional.ofNullable(sig));

            return hydrate(spec);
        } finally {
            if ((onErrors != null) && !outErrors.isEmpty()) {
                onErrors.accept(outErrors);
            }

            outErrors = null;
        }
    }

    /**
     * Parse version
     * @param section name for errors
     * @return parsed version
     */
    private IfaceSpecRI.Version parseVersion(String section) {
        var ver = parseStringProp(section);

        if (ver != null) {
            var m = verRe.matcher(ver);

            if (m.matches()) {
                return new IfaceSpecRI.Version(
                        ver, Integer.parseInt(m.group("major")), Integer.parseInt(m.group("minor")));
            } else {
                addError("invalid iface ''{0}'': ''{1}''", section, ver);
            }
        }

        return null;
    }

    /**
     * Parse string property
     * @param prop property name
     * @return String value or null
     */
    private String parseStringProp(String prop) {
        if (checkToken(JsonToken.VALUE_STRING, "prop ''{0}'' is not string", prop)) {
            return parser.getString();
        } else {
            parser.skipChildren();
            return null;
        }
    }

    /**
     * Parse string item
     * @param prop property name
     * @return String value or null
     */
    private String parseStringItem(String prop) {
        if (checkToken(JsonToken.VALUE_STRING, "prop ''{0}'' item is not string", prop)) {
            return parser.getString();
        } else {
            parser.skipChildren();
            return null;
        }
    }

    /**
     * Parse message size property
     * @param prop property name
     * @return Integer size or null
     */
    private Integer parseSize(String prop) {
        var sizeStr = parseStringProp(prop);

        if (sizeStr != null) {
            var m = sizeRe.matcher(sizeStr);

            if (m.matches()) {
                var parsed_size = Integer.parseInt(m.group("num"));
                switch (m.group("unit")) {
                    case "B":
                        break;
                    case "K":
                        parsed_size *= 1024;
                        break;
                    case "M":
                        parsed_size *= (1024 * 1024);
                        break;
                    default:
                        assert (false);
                }

                return parsed_size;
            } else {
                addError("prop ''{0}'' has invalid format", prop);
            }
        }

        return null;
    }

    /**
     * Get normalize message size
     * @param size in bytes
     * @return size string
     */
    private String sizeToString(int size) {
        if ((size % (1024 * 1024)) == 0) {
            return String.format("%dM", (size / (1024 * 1024)));
        } else if ((size % 1024) == 0) {
            return String.format("%dK", (size / 1024));
        } else {
            return String.format("%dB", size);
        }
    }

    /**
     * Parse boolean property
     * @param prop property name
     * @return true or null
     */
    private boolean parseTrue(String prop) {
        if (checkToken(JsonToken.VALUE_TRUE, "prop ''{0}'' can be set only to ''true''", prop)) {
            return true;
        } else {
            parser.skipChildren();
            return false;
        }
    }

    /**
     * Parse integer property
     * @param prop property name
     * @return Integer or null
     */
    private Integer parseInteger(String prop) {
        switch (token) {
            case VALUE_NUMBER_INT:
                switch (parser.getNumberType()) {
                    case INT:
                        return parser.getIntValue();
                    default:
                        addError("unsupported number value: ''{0}''", parser.getNumberType());
                        return null;
                }
            default:
                addError("unsupported value for ''{0}''", prop);
                parser.skipChildren();
                return null;
        }
    }

    /**
     * Parse "itemOrder" according to identified required value.
     * @param required the current expected value
     */
    private void parseItemOrder(int required) {
        var size = parseInteger("itemOrder");

        if (size == null || size != required) {
            addError("Invalid ''itemOrder''");
        }
    }

    /**
     * Parse number property
     * @param prop property name
     * @return Number or null
     */
    private Number parseNumber(String prop) {
        switch (token) {
            case VALUE_NUMBER_FLOAT:
            case VALUE_NUMBER_INT:
                switch (parser.getNumberType()) {
                    case DOUBLE:
                        return parser.getDoubleValue();
                    case FLOAT:
                        // unreachable by fact, not a coverage bug
                        return parser.getFloatValue();
                    case INT:
                        return parser.getIntValue();
                    case LONG:
                        return parser.getLongValue();
                    default:
                        addError("unsupported number value: ''{0}''", parser.getNumberType());
                        return null;
                }
            case VALUE_STRING: {
                // We need to know the merged type to identify the type of
                // storage class constraint, either explicit or implicit.
                // This is available at later stage during type hydration.
                var value = parser.getString();
                return new StringNumberHolder() {
                    @Override
                    public String toString() {
                        return value;
                    }
                };
            }
            default:
                addError("unsupported value for ''{0}''", prop);
                parser.skipChildren();
                return null;
        }
    }

    /**
     * Parse default value
     * @return Value object
     */
    private TransitSpec.Value parseValue() {
        switch (token) {
            case VALUE_NULL:
                return new ValueRI.NullValue();
            case VALUE_FALSE:
                return new ValueRI.BoolValue(false);
            case VALUE_TRUE:
                return new ValueRI.BoolValue(true);
            case VALUE_STRING:
                return new ValueRI.StringValue(parser.getString());
            case VALUE_NUMBER_FLOAT:
            case VALUE_NUMBER_INT:
                switch (parser.getNumberType()) {
                    case DOUBLE:
                        return new ValueRI.DoubleValue(parser.getDoubleValue());
                    case FLOAT:
                        // unreachable by fact, not a coverage bug
                        return new ValueRI.FloatValue(parser.getFloatValue());
                    case INT:
                        return new ValueRI.IntValue(parser.getIntValue());
                    case LONG:
                        return new ValueRI.LongValue(parser.getLongValue());
                    default:
                        addError("unsupported number value: ''{0}''", parser.getNumberType());
                        return null;
                }
            case START_OBJECT: {
                var keys = new ArrayList<String>();
                var values = new ArrayList<TransitSpec.Value>();
                for (var key = parser.nextName(); key != null; key = parser.nextName()) {
                    token = parser.nextToken();
                    keys.add(key);
                    values.add(parseValue());
                }
                return new ValueRI.MapValue(keys.toArray(new String[0]), values.toArray(new TransitSpec.Value[0]));
            }
            case START_ARRAY: {
                var values = new ArrayList<TransitSpec.Value>();
                for (token = parser.nextToken(); token != JsonToken.END_ARRAY; token = parser.nextToken()) {
                    values.add(parseValue());
                }
                return new ValueRI.SequenceValue(values.toArray(new TransitSpec.Value[0]));
            }
            default:
                addError("unsupported default value");
                parser.skipChildren();
                return null;
        }
    }

    /**
     * Write value
     * @param g JSON generator
     * @param value to write
     */
    private void writeValue(JsonGenerator g, TransitSpec.Value value) {
        switch (value.storageType()) {
            case T_bool:
                g.writeBoolean(value.asBool());
                break;
            case T_int:
                g.writeNumber(value.asInt());
                break;
            case T_long:
                g.writeNumber(value.asLong());
                break;
            case T_float:
                g.writeNumber(value.asFloat());
                break;
            case T_double:
                g.writeNumber(value.asDouble());
                break;
            case T_decimal:
                g.writeString(value.asString());
                break;
            case T_string:
                g.writeString(value.asString());
                break;
            case T_map:
                g.writeStartObject();
                for (int i = 0, c = value.itemCount(); i < c; ++i) {
                    g.writeName(value.getName(i));
                    writeValue(g, value.getItem(i));
                }
                g.writeEndObject();
                break;
            case T_seq:
                g.writeStartArray();
                for (int i = 0, c = value.itemCount(); i < c; ++i) {
                    writeValue(g, value.getItem(i));
                }
                g.writeEndArray();
                break;
            case T_data:
                g.writeString(value.asString());
                break;
            case T_datetime:
                g.writeString(value.asString());
                break;
            case T_bitset:
                g.writeString(value.asString());
                break;
            case T_null:
                g.writeNull();
                break;
            default:
                addError("Unsupported value for write: ''{0}''", value.storageType());
        }
    }

    /**
     * Parse type reference
     * @param prop property name
     * @return parsed type
     */
    private IfaceSpecRI.Type parseTypeVariation(String prop) {
        if (token == JsonToken.VALUE_STRING) {
            return new IfaceSpecRI.Type(parser.getString());
        } else if (token == JsonToken.START_ARRAY) {
            var variation = new ArrayList<IfaceSpec.Type>();
            for (token = parser.nextToken(); token != JsonToken.END_ARRAY; token = parser.nextToken()) {
                var typeStr = parseStringItem(MessageFormat.format("type variation in {0}", prop));
                if (typeStr == null) {
                    // pass
                } else if (variation.stream().anyMatch(v -> v.itemName().equals(typeStr))) {
                    addError("type in variation duplicate: ''{0}''", typeStr);
                } else {
                    variation.add(new IfaceSpecRI.Type(typeStr));
                }
            }

            if (variation.isEmpty()) {
                addError("type variation is empty");
                return null;
            }

            return new IfaceSpecRI.Type(variation, null);
        }

        parser.skipChildren();
        return null;
    }

    /**
     * Parse FTN3 storage "class".
     * @param prop property name.
     * @return storage class or null
     */
    private TransitSpec.StorageClass parseStorageClass(String prop) {
        var storageClsName = parseStringProp(prop);

        if (storageClsName == null) {
            return null;
        }

        var storageCls = StorageClassRI.getStorageClass(storageClsName);

        if (storageCls == null) {
            addError("unsupported value ''{0}'' in ''{1}''", storageClsName, prop);
        }

        return storageCls;
    }

    /**
     * Parse "types" section.
     * @return parsed types
     */
    private Map<String, IfaceSpec.Type> parseTypes() {
        var types = new LinkedHashMap<String, IfaceSpec.Type>();

        for (var typeName = parser.nextName(); typeName != null; typeName = parser.nextName()) {
            token = parser.nextToken();

            pushContext(MessageFormat.format("types[{0}]", typeName));

            if (!typeRe.matcher(typeName).matches()) {
                addError("invalid type name: ''{0}''", typeName);
            }

            boolean isCompiledSpec = false;
            IfaceSpec.Type type = null;
            Number min = null;
            Number max = null;
            TransitSpec.StorageClass storageClass = null;
            Integer minlen = null;
            Integer maxlen = null;
            String regex = null;
            Set<String> samples = null;
            IfaceSpec.Type keytype = null;
            IfaceSpec.Type elemtype = null;
            Map<String, IfaceSpec.Type.Field> fields = null;
            List<TransitSpec.Value> items = null;
            String desc = null;
            List<IfaceSpec.Type> variation = null;

            if (token == JsonToken.START_OBJECT) {
                for (var typeProp = parser.nextName(); typeProp != null; typeProp = parser.nextName()) {
                    token = parser.nextToken();

                    switch (typeProp) {
                        case "itemOrder":
                            parseItemOrder(types.size());
                            isCompiledSpec = true;
                            break;

                        case "type":
                            if (isCompiledSpec) {
                                type = parseTypeVariation(typeProp);
                            } else {
                                // Type invariant is forbidden as extended attributes assume a
                                // specific base type.
                                var typeStr = parseStringProp(typeProp);
                                if (typeStr != null) {
                                    type = new IfaceSpecRI.Type(typeStr);
                                }
                            }
                            break;
                        case "min":
                            min = parseNumber(typeProp);
                            break;
                        case "max":
                            max = parseNumber(typeProp);
                            break;
                        case "class":
                            storageClass = parseStorageClass(typeProp);
                            break;
                        case "minlen":
                            minlen = parseInteger(typeProp);
                            break;
                        case "maxlen":
                            maxlen = parseInteger(typeProp);
                            break;
                        case "regex":
                            regex = parseStringProp(typeProp);
                            break;
                        case "samples":
                            if (checkToken(JsonToken.START_ARRAY, "''{0}'' is not array", typeProp)) {
                                samples = new LinkedHashSet<>();

                                for (token = parser.nextToken();
                                        token != JsonToken.END_ARRAY;
                                        token = parser.nextToken()) {
                                    var sample = parseStringItem(typeProp);

                                    if (sample != null && !samples.add(sample)) {
                                        addError("duplicate ''samples'' item: ''{0}''", sample);
                                    }
                                }

                                if (samples.isEmpty()) {
                                    addError("''{0}'' is empty", typeProp);
                                    samples = null;
                                }
                            } else {
                                parser.skipChildren();
                            }
                            break;
                        case "keytype":
                            keytype = parseTypeVariation(typeProp);
                            break;
                        case "elemtype":
                            elemtype = parseTypeVariation(typeProp);
                            break;
                        case "fields":
                            assertToken(JsonToken.START_OBJECT, "prop ''{0}'' is not object", typeProp);
                            fields = new LinkedHashMap<>();

                            for (var fieldName = parser.nextName(); fieldName != null; fieldName = parser.nextName()) {
                                token = parser.nextToken();

                                pushContext(MessageFormat.format("fields[{0}]", fieldName));

                                if (!paramRe.matcher(fieldName).matches()) {
                                    addError("invalid field name: ''{0}''", fieldName);
                                }

                                IfaceSpecRI.Type fieldType = null;
                                boolean optional = false;
                                String fieldDesc = null;

                                if (token == JsonToken.START_OBJECT) {
                                    for (var paramProp = parser.nextName();
                                            paramProp != null;
                                            paramProp = parser.nextName()) {
                                        token = parser.nextToken();
                                        switch (paramProp) {
                                            case "itemOrder":
                                                parseItemOrder(fields.size());
                                                break;
                                            case "type":
                                                fieldType = parseTypeVariation(paramProp);
                                                break;
                                            case "optional":
                                                optional = parseTrue(paramProp);
                                                break;
                                            case "desc":
                                                fieldDesc = parseStringProp(paramProp);
                                                break;
                                            default:
                                                addError("unknown FTN3 type field property: ''{0}''", paramProp);
                                                parser.skipChildren();
                                        }
                                    }
                                } else {
                                    fieldType = parseTypeVariation("type shortcut");
                                }

                                if (fieldType != null) {
                                    fields.put(
                                            fieldName,
                                            new IfaceSpecRI.Type.Field(
                                                    fields.size(),
                                                    fieldType,
                                                    optional,
                                                    Optional.ofNullable(fieldDesc)));
                                } else {
                                    addError("field type is undefined");
                                }

                                popContext();
                            }

                            if (fields.isEmpty()) {
                                addError("prop ''{0}'' is empty", typeProp);
                                fields = null;
                            }
                            break;
                        case "items":
                            if (checkToken(JsonToken.START_ARRAY, "''{0}'' is not array", typeProp)) {
                                items = new ArrayList<>();

                                for (token = parser.nextToken();
                                        token != JsonToken.END_ARRAY;
                                        token = parser.nextToken()) {
                                    switch (token) {
                                        case VALUE_STRING:
                                        case VALUE_NUMBER_INT:
                                            items.add(parseValue());
                                            break;
                                        default:
                                            addError("invalid ''{0}'' value", typeProp);
                                            parser.skipChildren();
                                    }
                                }

                                if (items.isEmpty()) {
                                    addError("''{0}'' is empty", typeProp);
                                    items = null;
                                }
                            } else {
                                parser.skipChildren();
                            }
                            break;
                        case "desc":
                            desc = parseStringProp(typeProp);
                            break;
                        default:
                            addError("Unknown FTN3 type property: ''{0}''", typeProp);
                            parser.skipChildren();
                    }
                }

                if (type == null) {
                    addError("''type'' attribute is required");
                }
            } else {
                type = parseTypeVariation("type alias");
            }

            if (type != null) {
                var variationOpt = type.variation();

                if (variationOpt.isPresent()) {
                    variation = variationOpt.get();
                    type = null;
                }
            }

            popContext();

            types.put(
                    typeName,
                    new IfaceSpecRI.Type(
                            null,
                            typeName,
                            types.size(),
                            Optional.ofNullable(type),
                            Optional.ofNullable(min),
                            Optional.ofNullable(max),
                            Optional.ofNullable(storageClass),
                            Optional.ofNullable(minlen),
                            Optional.ofNullable(maxlen),
                            Optional.ofNullable(regex),
                            Optional.ofNullable(samples),
                            Optional.ofNullable(keytype),
                            Optional.ofNullable(elemtype),
                            Optional.ofNullable(fields),
                            Optional.ofNullable(items),
                            Optional.ofNullable(desc),
                            Optional.ofNullable(variation),
                            Optional.empty()));
        }

        if (types.isEmpty()) {
            addError("''types'' is empty");
            return null;
        }

        return types;
    }

    /**
     * Parse "funcs" section.
     *
     * @param funcs the previous value of funcs.
     * @param isEvent if it is "events" or "funcs" section.
     * @return parsed funcs
     */
    private Map<String, IfaceSpec.Func> parseFuncs(Map<String, IfaceSpec.Func> funcs, boolean isEvent) {
        if (funcs == null) {
            funcs = new LinkedHashMap<String, IfaceSpec.Func>();
        }

        var scope = isEvent ? "events" : "funcs";
        var re = isEvent ? eventRe : funcRe;

        for (var funcName = parser.nextName(); funcName != null; funcName = parser.nextName()) {
            token = parser.nextToken();

            pushContext(MessageFormat.format("{0}[{1}]", scope, funcName));

            if (!re.matcher(funcName).matches()) {
                addError("invalid ''{0}'' name: ''{1}''", scope, funcName);
            }

            assertToken(JsonToken.START_OBJECT, "func definition is not object");

            Map<String, IfaceSpec.Func.Param> params = null;
            Map<String, IfaceSpec.Func.Result> resultVars = null;
            IfaceSpec.Func.Result result = null;
            boolean rawupload = false;
            boolean rawresult = false;
            Set<String> throwsList = null;
            boolean heavy = false;
            Integer maxreqsize = null;
            Integer maxrspsize = null;
            String seclvl = null;
            String desc = null;

            for (var funcProp = parser.nextName(); funcProp != null; funcProp = parser.nextName()) {
                token = parser.nextToken();
                int parsed_size = 0;

                switch (funcProp) {
                    case "itemOrder":
                        parseItemOrder(funcs.size());
                        break;

                    case "params":
                        assertToken(JsonToken.START_OBJECT, "prop ''{0}'' is not object", funcProp);
                        params = new LinkedHashMap<>();

                        for (var paramName = parser.nextName(); paramName != null; paramName = parser.nextName()) {
                            token = parser.nextToken();

                            pushContext(MessageFormat.format("params[{0}]", paramName));

                            if (!paramRe.matcher(paramName).matches()) {
                                addError("invalid param name: ''{0}''", paramName);
                            }

                            IfaceSpecRI.Type paramType = null;
                            TransitSpec.Value defaultValue = null;
                            String paramDesc = null;

                            if (token == JsonToken.START_OBJECT) {
                                for (var paramProp = parser.nextName();
                                        paramProp != null;
                                        paramProp = parser.nextName()) {
                                    token = parser.nextToken();
                                    switch (paramProp) {
                                        case "itemOrder":
                                            parseItemOrder(params.size());
                                            break;
                                        case "type":
                                            paramType = parseTypeVariation(paramProp);
                                            break;
                                        case "default":
                                            defaultValue = parseValue();
                                            break;
                                        case "desc":
                                            paramDesc = parseStringProp(paramProp);
                                            break;
                                        default:
                                            addError("unknown FTN3 func param property: ''{0}''", paramProp);
                                            parser.skipChildren();
                                    }
                                }
                            } else {
                                paramType = parseTypeVariation("type shortcut");
                            }

                            if (paramType != null) {
                                params.put(
                                        paramName,
                                        new IfaceSpecRI.Func.Param(
                                                params.size(),
                                                paramType,
                                                Optional.ofNullable(defaultValue),
                                                Optional.ofNullable(paramDesc)));
                            } else {
                                addError("param type is undefined");
                            }

                            popContext();
                        }

                        if (params.isEmpty()) {
                            addError("prop ''{0}'' is empty", funcProp);
                            params = null;
                        }

                        break;
                    case "result":
                        if (token == JsonToken.VALUE_STRING) {
                            result = new IfaceSpecRI.Func.Result(
                                    0, new IfaceSpecRI.Type(parser.getString()), Optional.empty());
                        } else if (token == JsonToken.START_OBJECT) {
                            resultVars = new LinkedHashMap<>();
                            for (var resName = parser.nextName(); resName != null; resName = parser.nextName()) {
                                token = parser.nextToken();

                                pushContext(MessageFormat.format("result[{0}]", resName));

                                if (!paramRe.matcher(resName).matches()) {
                                    addError("invalid result name: ''{0}''", resName);
                                }

                                IfaceSpecRI.Type resType = null;
                                String resDesc = null;

                                if (token == JsonToken.START_OBJECT) {
                                    for (var resProp = parser.nextName();
                                            resProp != null;
                                            resProp = parser.nextName()) {
                                        token = parser.nextToken();
                                        switch (resProp) {
                                            case "itemOrder":
                                                parseItemOrder(resultVars.size());
                                                break;
                                            case "type":
                                                resType = parseTypeVariation(resProp);
                                                break;
                                            case "desc":
                                                resDesc = parseStringProp(resProp);
                                                break;
                                            default:
                                                addError("unknown FTN3 func result property: ''{0}''", resProp);
                                                parser.skipChildren();
                                        }
                                    }
                                } else {
                                    resType = parseTypeVariation("type shortcut");
                                }

                                if (resType != null) {
                                    resultVars.put(
                                            resName,
                                            new IfaceSpecRI.Func.Result(
                                                    resultVars.size(), resType, Optional.ofNullable(resDesc)));
                                } else {
                                    addError("result type is undefined");
                                }
                                popContext();
                            }
                        } else {
                            addError("prop ''{0}'' has invalid format", funcProp);
                        }

                        if (resultVars != null && resultVars.isEmpty()) {
                            addError("prop ''{0}'' is empty", funcProp);
                            resultVars = null;
                        }
                        break;
                    case "throws":
                        assertToken(JsonToken.START_ARRAY, "prop ''{0}'' is not array", funcProp);
                        throwsList = new LinkedHashSet<>();

                        for (token = parser.nextToken(); token != JsonToken.END_ARRAY; token = parser.nextToken()) {
                            var throwsStr = parseStringItem(funcProp);

                            if (throwsStr != null && !throwsList.add(throwsStr)) {
                                addError("duplicate ''throws'' item: ''{0}''", throwsStr);
                            }
                        }

                        if (throwsList.isEmpty()) {
                            addError("prop ''{0}'' is empty", funcProp);
                            throwsList = null;
                        }
                        break;
                    case "rawupload":
                        rawupload = parseTrue(funcProp);
                        break;
                    case "rawresult":
                        rawresult = parseTrue(funcProp);
                        break;
                    case "heavy":
                        heavy = parseTrue(funcProp);
                        break;

                    case "maxreqsize":
                        maxreqsize = parseSize(funcProp);
                        break;
                    case "maxrspsize":
                        maxrspsize = parseSize(funcProp);
                        break;

                    case "seclvl":
                        seclvl = parseStringProp(funcProp);
                        break;
                    case "desc":
                        desc = parseStringProp(funcProp);
                        break;
                    default:
                        addError("Unknown FTN3 func property: ''{0}''", funcProp);
                        parser.skipChildren();
                }
            }

            popContext();

            if (funcs.containsKey(funcName)) {
                addError("function or event ''{0}'' already exists", funcName);
                continue;
            }

            funcs.put(
                    funcName,
                    new IfaceSpecRI.Func(
                            null,
                            funcName,
                            funcs.size(),
                            Optional.ofNullable(params),
                            Optional.ofNullable(resultVars),
                            Optional.ofNullable(result),
                            rawupload,
                            rawresult,
                            Optional.ofNullable(throwsList),
                            heavy,
                            Optional.ofNullable(maxreqsize),
                            Optional.ofNullable(maxrspsize),
                            Optional.ofNullable(seclvl),
                            Optional.ofNullable(desc),
                            isEvent));
        }

        if (funcs.isEmpty()) {
            addError("''funcs'' is empty");
            return null;
        }

        return funcs;
    }

    /**
     * Load depedency
     * @param ifacever FTN3 ifacever
     * @return loaded dependency spec or null
     */
    private IfaceSpec loadDependency(String ifacever) {
        var res = loader.loadIface(ifacever, (errs) -> outErrors.addAll(errs));
        return res.orElse(null);
    }

    /**
     * Add error to the output.
     * @param err message, including formatters
     * @param args optional formatting arguments
     */
    private void addError(String err, Object... args) {
        err = MessageFormat.format(err, args);
        err = MessageFormat.format("{0}: {1}", String.join(":", context), err);
        outErrors.add(err);
    }

    /**
     * Push error context.
     * @param part context short description
     */
    private void pushContext(String part) {
        context.addLast(part);
    }

    /**
     * Push function or event context
     * @param funcDef function or event definition.
     */
    private void pushFuncContext(IfaceSpec.Func funcDef) {
        var funcName = funcDef.itemName();
        var scope = funcDef.isEvent() ? "events" : "funcs";
        pushContext(MessageFormat.format("{0}[{1}]", scope, funcName));
    }

    /**
     * Pop error context.
     */
    private void popContext() {
        context.removeLast();
    }

    /**
     * Non-throwing token type check.
     * @param reference reference token type
     * @param err see addError()
     * @param args see addError()
     * @return true, if valid
     */
    private boolean checkToken(JsonToken reference, String err, Object... args) {
        if (token != reference) {
            addError(err, args);
            return false;
        }

        return true;
    }

    /**
     * Throwing token type check.
     * @param reference reference token type
     * @param err see addError()
     * @param args see addError()
     */
    private void assertToken(JsonToken reference, String err, Object... args) {
        if (!checkToken(reference, err, args)) {
            throw new ValidationError(ValidationError.InternalError, outErrors.get(outErrors.size() - 1));
        }
    }

    /**
     * Hydrate type with proper references
     * @param spec parsed spec
     * @param name parse-time type name
     * @return linked type
     */
    private IfaceSpec.Type lookupType(IfaceSpec spec, String name) {
        var type = spec.lookupType(name);

        if (!type.isPresent()) {
            addError("unknown type ''{0}''", name);
            return null;
        }

        if (type.get().ifacever() == null) {
            addError("custom type ''{0}'' must be defined before its reference", name);
        }

        return type.get();
    }

    /**
     * In-place hydration of type variation
     * @param spec parsed spec
     * @param variation parse-time type variation
     * @return frozen variation
     */
    private List<IfaceSpec.Type> hydrateVariation(IfaceSpec spec, List<IfaceSpec.Type> variation) {
        for (var iter = variation.listIterator(); iter.hasNext(); ) {
            var type = iter.next();
            iter.set(lookupType(spec, type.itemName()));
        }

        return Collections.unmodifiableList(variation);
    }

    /**
     * Hydration of parse-time type reference
     * @param spec parsed spec
     * @param typeRef parse-time type reference
     * @return linked type
     */
    private IfaceSpec.Type hydrateTypeRef(IfaceSpec spec, IfaceSpec.Type typeRef) {
        var name = typeRef.itemName();

        if (name != null) {
            return lookupType(spec, name);
        }

        var variationOpt = typeRef.variation();

        if (variationOpt.isPresent()) {
            var variation = variationOpt.get();
            variation = hydrateVariation(spec, variation);
            var mergedTypes = buildBaseTypeVariants(new IfaceSpecRI.Type(variation, null));
            return new IfaceSpecRI.Type(variation, mergedTypes);
        }

        // Unreachable code
        throw new IllegalStateException("Unreachable in type reference");
    }

    /**
     * Parse integer constraint
     * @param value current value, nullable
     * @return instance of decimal or null
     */
    private BigDecimal hydrateInteger(String value) {
        try {
            return new BigDecimal(new BigInteger(value));
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException();
        }
    }

    /**
     * Parse decimal constraint
     * @param value current value, nullable
     * @return instance of decimal or null
     */
    private BigDecimal hydrateDecimal(String value) {
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException();
        }
    }

    /**
     * Get hydrate conversion function for numbers
     * @param storageClass related storage class
     * @return conversion function
     */
    Function<String, Number> numberHydrateConversion(TransitSpec.StorageClass storageClass) {
        switch (storageClass.value()) {
            case TransitSpec.StorageClass.CLASS_date:
                return DateTime::ofDate;
            case TransitSpec.StorageClass.CLASS_time:
                return DateTime::ofTime;
            case TransitSpec.StorageClass.CLASS_timestamp:
                return DateTime::ofTimestamp;
            case TransitSpec.StorageClass.CLASS_duration:
                return DateTime::ofDuration;
            case TransitSpec.StorageClass.CLASS_period:
                return DateTime::ofPeriod;
            default:
                if (storageClass.types().contains(IfaceSpec.TYPE_integer)) {
                    return this::hydrateInteger;
                } else if (storageClass.types().contains(IfaceSpec.TYPE_decimal)) {
                    return this::hydrateDecimal;
                } else {
                    return null;
                }
        }
    }

    /**
     * Get hydrate conversion function for general values
     * @param storageClass related storage class
     * @return conversion function
     */
    Function<String, TransitSpec.Value> valueHydrateConversion(TransitSpec.StorageClass storageClass) {
        switch (storageClass.value()) {
            case TransitSpec.StorageClass.CLASS_string:
            case TransitSpec.StorageClass.CLASS_value:
                return (v) -> new ValueRI.StringValue(v);

            case TransitSpec.StorageClass.CLASS_date:
            case TransitSpec.StorageClass.CLASS_time:
            case TransitSpec.StorageClass.CLASS_timestamp:
            case TransitSpec.StorageClass.CLASS_duration:
            case TransitSpec.StorageClass.CLASS_period: {
                var conv = numberHydrateConversion(storageClass);
                return (v) -> new ValueRI.DateTimeValue((DateTime) conv.apply(v));
            }
            case TransitSpec.StorageClass.CLASS_int8:
            case TransitSpec.StorageClass.CLASS_uint8:
            case TransitSpec.StorageClass.CLASS_int16:
            case TransitSpec.StorageClass.CLASS_uint16:
            case TransitSpec.StorageClass.CLASS_int32:
                return (v) -> new ValueRI.IntValue(Integer.parseInt(v));

            case TransitSpec.StorageClass.CLASS_uint32:
            case TransitSpec.StorageClass.CLASS_int64:
                return (v) -> new ValueRI.LongValue(Long.parseLong(v));

            case TransitSpec.StorageClass.CLASS_uint64:
            case TransitSpec.StorageClass.CLASS_int128:
            case TransitSpec.StorageClass.CLASS_uint128:
            case TransitSpec.StorageClass.CLASS_int256:
            case TransitSpec.StorageClass.CLASS_uint256:
                return (v) -> new ValueRI.DecimalValue(hydrateInteger(v));

            case TransitSpec.StorageClass.CLASS_bfloat16:
            case TransitSpec.StorageClass.CLASS_float16:
            case TransitSpec.StorageClass.CLASS_float32:
            case TransitSpec.StorageClass.CLASS_float64:
                return (v) -> new ValueRI.DecimalValue(hydrateDecimal(v));

            default:
                if (storageClass.storageType() == TransitSpec.Value.StorageType.T_decimal) {
                    return (v) -> new ValueRI.DecimalValue(hydrateDecimal(v));
                }

                return null;
        }
    }

    /**
     * Hydration and freezing of parse-time types
     * @param spec parsed spec
     * @param types parse-time types structure
     */
    private void hydrateTypes(IfaceSpec spec, Map<String, IfaceSpec.Type> types) {
        types.forEach((typeName, typeDef) -> {
            pushContext(MessageFormat.format("types[{0}]", typeName));

            // Base type + variation freezing
            // ---
            var baseType = typeDef.type();
            var variation = typeDef.variation();

            if (baseType.isPresent()) {
                baseType = Optional.ofNullable(lookupType(spec, baseType.get().itemName()));
            } else if (variation.isPresent()) {
                variation = Optional.of(hydrateVariation(spec, variation.get()));
            }

            // Key type
            // ---
            var keytype = typeDef.keytype();

            if (keytype.isPresent()) {
                keytype = Optional.ofNullable(hydrateTypeRef(spec, keytype.get()));
            }

            // Element type
            // ---
            var elemtype = typeDef.elemtype();

            if (elemtype.isPresent()) {
                elemtype = Optional.ofNullable(hydrateTypeRef(spec, elemtype.get()));
            }

            // Fields type + freezing
            // ---
            var fields = typeDef.fields();

            if (fields.isPresent()) {
                var fieldsMap = fields.get();
                fieldsMap.forEach((fieldName, fieldDef) -> {
                    fieldsMap.put(
                            fieldName,
                            new IfaceSpecRI.Type.Field(
                                    fieldDef.itemOrder(),
                                    hydrateTypeRef(spec, fieldDef.type()),
                                    fieldDef.optional(),
                                    fieldDef.desc()));
                });
                fields = Optional.of(Collections.unmodifiableMap(fieldsMap));
            }

            // Items freezing
            // ---
            var items = typeDef.items();

            if (items.isPresent()) {
                items = Optional.of(Collections.unmodifiableList(items.get()));
            }

            // Synth types
            // ---
            var mergedTypes = buildBaseTypeVariants(new IfaceSpecRI.Type(
                    spec.ifacever(),
                    typeName,
                    typeDef.itemOrder(),
                    baseType,
                    typeDef.min(),
                    typeDef.max(),
                    typeDef.storageClass(),
                    typeDef.minlen(),
                    typeDef.maxlen(),
                    typeDef.regex(),
                    typeDef.samples(),
                    keytype,
                    elemtype,
                    fields,
                    items,
                    typeDef.desc(),
                    variation,
                    Optional.empty()));

            // Late handling of String min/max
            // ---

            var min = typeDef.min().orElse(null);
            var max = typeDef.max().orElse(null);

            if (mergedTypes.size() == 1 && (min instanceof StringNumberHolder || max instanceof StringNumberHolder)) {
                var mergedTypeDef = mergedTypes.get(0);
                var mergeStorageClass = mergedTypeDef.storageClass().orElse(null);

                if (mergeStorageClass == null) {
                    addError("string ''min'' and ''max'' constraint require storage ''class''");
                } else {
                    var conv = numberHydrateConversion(mergeStorageClass);

                    if (conv == null) {
                        addError("unsupported string ''min/max'' for ''{0}''", mergeStorageClass.value());
                    } else {
                        if (min != null) {
                            try {
                                min = conv.apply(min.toString());
                            } catch (IllegalArgumentException ex) {
                                addError("unsupported string value for ''min'': ''{0}''", min.toString());
                            }
                        }
                        if (max != null) {
                            try {
                                max = conv.apply(max.toString());
                            } catch (IllegalArgumentException ex) {
                                addError("unsupported string value for ''max'': ''{0}''", max.toString());
                            }
                        }
                    }
                }
            }

            // ---
            // Items cannot be defined over a variation.
            var firstStorageClass = mergedTypes
                    .get(0)
                    .storageClass()
                    .orElse(IfaceSpecRI.Type.TypeEnum.storageClass().get())
                    .value();

            if (items.isPresent()
                    && (mergedTypes.size() == 1)
                    && !firstStorageClass.equals(TransitSpec.StorageClass.CLASS_value)
                    && !firstStorageClass.equals(TransitSpec.StorageClass.CLASS_string)) {
                var newItems = new ArrayList<TransitSpec.Value>();

                for (var item : items.get()) {
                    if (item.storageType() == TransitSpec.Value.StorageType.T_string) {
                        try {
                            item = new ValueRI.DecimalValue(hydrateInteger(item.asString()));
                        } catch (IllegalArgumentException ex) {
                            addError("''items'' must contain only string, integer or decimal integer-in-string values");
                        }
                    }
                    newItems.add(item);
                }

                items = Optional.of(Collections.unmodifiableList(newItems));
                mergedTypes = buildBaseTypeVariants(new IfaceSpecRI.Type(
                        spec.ifacever(),
                        typeName,
                        typeDef.itemOrder(),
                        baseType,
                        typeDef.min(),
                        typeDef.max(),
                        typeDef.storageClass(),
                        typeDef.minlen(),
                        typeDef.maxlen(),
                        typeDef.regex(),
                        typeDef.samples(),
                        keytype,
                        elemtype,
                        fields,
                        items,
                        typeDef.desc(),
                        variation,
                        Optional.empty()));
            }

            popContext();

            // In-place replacement
            types.put(
                    typeName,
                    new IfaceSpecRI.Type(
                            spec.ifacever(),
                            typeName,
                            typeDef.itemOrder(),
                            baseType,
                            Optional.ofNullable(min),
                            Optional.ofNullable(max),
                            typeDef.storageClass(),
                            typeDef.minlen(),
                            typeDef.maxlen(),
                            typeDef.regex(),
                            typeDef.samples(),
                            keytype,
                            elemtype,
                            fields,
                            items,
                            typeDef.desc(),
                            variation,
                            Optional.of(mergedTypes)));
        });
    }

    /**
     * Hydration and freezing of parse-time funcs
     * @param spec parsed spec
     * @param funcs parse-time funcs structure
     */
    private void hydrateFuncs(IfaceSpec spec, Map<String, IfaceSpec.Func> funcs) {
        funcs.forEach((funcName, funcDef) -> {
            pushFuncContext(funcDef);

            var params = funcDef.params();
            var resultVars = funcDef.resultVars();
            var result = funcDef.result();
            var throwsList = funcDef.throwsList();

            if (params.isPresent()) {
                var paramsMap = params.get();
                paramsMap.forEach((paramName, paramDef) -> {
                    var typeDef = hydrateTypeRef(spec, paramDef.type());
                    var defaultValue = paramDef.defaultValue().orElse(null);

                    if (defaultValue != null && defaultValue.storageType() == TransitSpec.Value.StorageType.T_string) {
                        TransitSpec.Value newDefault = null;

                        for (var mergedType : buildBaseTypeVariants(typeDef)) {
                            var storageClass = mergedType.storageClass().orElse(null);

                            if (storageClass == null) {
                                newDefault = defaultValue;
                                break;
                            } else {
                                try {
                                    var conv = valueHydrateConversion(storageClass);

                                    if (conv != null) {
                                        newDefault = conv.apply(defaultValue.asString());
                                        break;
                                    }
                                } catch (IllegalArgumentException ex) {
                                    // pass
                                }
                            }
                        }

                        if (newDefault == null) {
                            pushFuncContext(funcDef);
                            pushContext(paramName);
                            addError("default value does not match parameter type");
                            popContext();
                            popContext();
                        } else {
                            defaultValue = newDefault;
                        }
                    }

                    paramsMap.put(
                            paramName,
                            new IfaceSpecRI.Func.Param(
                                    paramDef.itemOrder(), typeDef, Optional.ofNullable(defaultValue), paramDef.desc()));
                });
                params = Optional.of(Collections.unmodifiableMap(paramsMap));
            }

            if (resultVars.isPresent()) {
                var resultsMap = resultVars.get();
                resultsMap.forEach((resName, resDef) -> {
                    resultsMap.put(
                            resName,
                            new IfaceSpecRI.Func.Result(
                                    resDef.itemOrder(), hydrateTypeRef(spec, resDef.type()), resDef.desc()));
                });
                resultVars = Optional.of(Collections.unmodifiableMap(resultsMap));
            }

            if (result.isPresent()) {
                var resDef = result.get();
                result = Optional.of(new IfaceSpecRI.Func.Result(
                        resDef.itemOrder(), hydrateTypeRef(spec, resDef.type()), resDef.desc()));
            }

            if (throwsList.isPresent()) {
                throwsList = Optional.of(Collections.unmodifiableSet(throwsList.get()));
            }

            popContext();

            // In-place
            funcs.put(
                    funcName,
                    new IfaceSpecRI.Func(
                            spec.ifacever(),
                            funcName,
                            funcDef.itemOrder(),
                            params,
                            resultVars,
                            result,
                            funcDef.rawupload(),
                            funcDef.rawresult(),
                            throwsList,
                            funcDef.heavy(),
                            funcDef.maxreqsize(),
                            funcDef.maxrspsize(),
                            funcDef.seclvl(),
                            funcDef.desc(),
                            funcDef.isEvent()));
        });
    }

    /**
     * Replace temporary type objects with proper references and freeze mutable
     * types.
     *
     * @param spec Parsed spec object.
     * @return new frozen spec or null on errors.
     */
    private Optional<IfaceSpec> hydrate(final IfaceSpecRI spec) {
        spec.types().ifPresent((types) -> hydrateTypes(spec, types));
        spec.funcs().ifPresent((funcs) -> hydrateFuncs(spec, funcs));

        // ---
        if (!outErrors.isEmpty()) {
            return Optional.empty();
        }

        // ---
        var frozen = new Object() {
            Map<String, IfaceSpec.Type> types = null;
            Map<String, IfaceSpec.Func> funcs = null;
            List<IfaceSpec> imports = null;
            Set<String> requires = null;
            String sig = null;
        };

        spec.types().ifPresent(v -> frozen.types = Collections.unmodifiableMap(v));
        spec.funcs().ifPresent(v -> frozen.funcs = Collections.unmodifiableMap(v));
        spec.imports().ifPresent(v -> frozen.imports = Collections.unmodifiableList(v));
        spec.requires().ifPresent(v -> frozen.requires = Collections.unmodifiableSet(v));
        spec.sig().ifPresent(v -> frozen.sig = v);

        if (frozen.sig == null) {
            frozen.sig = createSignature(spec);
        }

        // ---
        if (!outErrors.isEmpty()) {
            return Optional.empty();
        }

        // ---
        var frozenSpec = new IfaceSpecRI(
                spec.ifacever(),
                spec.iface(),
                spec.version(),
                spec.ftn3rev(),
                Optional.ofNullable(frozen.types),
                Optional.ofNullable(frozen.funcs),
                spec.desc(),
                spec.inherit(),
                Optional.ofNullable(frozen.imports),
                Optional.ofNullable(frozen.requires),
                Optional.ofNullable(frozen.sig));

        if (!validateInner(frozenSpec)) {
            return Optional.empty();
        }

        return Optional.of(frozenSpec);
    }

    /**
     * {@inheritDoc}
     */
    public boolean validate(IfaceSpec spec, Consumer<List<String>> onErrors) {
        reset();

        try {
            return validateInner(spec);
        } finally {
            if ((onErrors != null) && !outErrors.isEmpty()) {
                onErrors.accept(outErrors);
            }

            outErrors = null;
        }
    }

    /**
     * Internal validation.
     * @param spec iface object
     * @return true on success
     */
    private boolean validateInner(IfaceSpec spec) {
        var ftn3rev = spec.ftn3rev().orElse(new IfaceSpecRI.Version("1.0", 1, 0));
        final int ftn3major = ftn3rev.major();
        final int ftn3minor = ftn3rev.minor();

        if (ftn3major != 1 || ftn3minor > 10) {
            addError("unsupported ftn3rev: ''{0}''", ftn3rev.text());
            return false;
        }

        // ---
        var type_names = new HashSet<String>();
        var state = new Object() {
            boolean have_maxreqrspsize = false;
            boolean have_result_type = false;
            boolean have_type_variations = false;
            boolean have_string_minmaxlen = false;
            boolean have_string_samples = false;
            boolean have_map_keytype = false;
            boolean have_map_elemtype = false;
            boolean have_map_minmaxlen = false;
            boolean have_seclvl = false;
            boolean have_heavy = false;
            boolean have_events = false;
        };
        Consumer<String> inspect_type_name = (typeName) -> {
            type_names.add(typeName);

            switch (typeName) {
                case IfaceSpec.TYPE_data:
                case IfaceSpec.TYPE_set:
                case IfaceSpec.TYPE_enum:
                    // 'map' without constraints is a historically valid type for FTN3 v1.*
                    // case IfaceSpec.TYPE_map:
                    addError("''{0}'' type can be used only in custom type details", typeName);
                    break;
                default:
            }
        };
        Consumer<IfaceSpec.Type> inspect_type = (t) -> {
            var typeName = t.itemName();
            if (typeName != null) {
                inspect_type_name.accept(typeName);
            }
            t.variation().ifPresent(v -> {
                state.have_type_variations = true;
                v.forEach(vt -> inspect_type_name.accept(vt.itemName()));
            });
        };
        spec.inherit().ifPresent(inh -> {
            inh.ftn3rev().ifPresent(rev -> {
                if (ftn3major != rev.major() || ftn3minor < rev.minor()) {
                    addError("cannot inherit spec of incompatible ftn3rev: ''{0}''", inh.ifacever());
                }
            });

            // Assume all dependencies are pre-validated
            // validate(inh, outErrors);

            checkCompat(spec, inh, true);
        });
        spec.imports().ifPresent(imports -> {
            imports.forEach(imp -> {
                imp.ftn3rev().ifPresent(rev -> {
                    if (ftn3major != rev.major() || ftn3minor < rev.minor()) {
                        addError("cannot import spec of incompatible ftn3rev: ''{0}''", imp.ifacever());
                    }
                });

                // Assume all dependencies are pre-validated
                // validate(imp, outErrors);

                checkCompat(spec, imp, true);
            });
        });
        spec.types().ifPresent(types -> {
            types.forEach((typeName, typeDef) -> {
                pushContext(MessageFormat.format("types[{0}]", typeName));

                IfaceSpec.Type mergedTypeDef = null;

                if (typeDef.type().isPresent()) {
                    var bt = typeDef.type().get();
                    type_names.add(bt.itemName());

                    var variationBases = buildBaseTypeVariants(typeDef);

                    // Constraints are not allowed on variations.
                    if (variationBases.size() == 1) {
                        mergedTypeDef = variationBases.get(0);
                    }
                }

                typeDef.variation().ifPresent(v -> {
                    state.have_type_variations = true;
                    v.forEach(bt -> {
                        inspect_type_name.accept(bt.itemName());
                    });
                });
                typeDef.fields().ifPresent(fields -> {
                    fields.forEach((m, f) -> {
                        inspect_type.accept(f.type());
                    });
                });
                typeDef.keytype().ifPresent(keytype -> {
                    inspect_type.accept(keytype);
                });
                typeDef.elemtype().ifPresent(elemtype -> {
                    inspect_type.accept(elemtype);
                });

                String base_type = null;

                if (mergedTypeDef != null) {
                    base_type = mergedTypeDef.itemName();
                } else {
                    // For checking of invalid constraints
                    mergedTypeDef = typeDef;
                }

                var min = mergedTypeDef.min().orElse(null);
                var max = mergedTypeDef.max().orElse(null);

                if (min != null || max != null) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    switch (base_type) {
                        case IfaceSpec.TYPE_integer:
                        case IfaceSpec.TYPE_number:
                        case IfaceSpec.TYPE_decimal:
                            break;
                        default:
                            addError("''min''/''max'' is supported only for ''number'', ''integer'' and ''decimal''");
                    }

                    if (min != null && max != null && compareNumbers(min, max) > 0) {
                        addError("''min'' must not be greater than ''max''");
                    }
                }

                var storageClass = mergedTypeDef.storageClass().orElse(null);

                if (storageClass != null) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    if (!storageClass.types().contains(base_type)) {
                        addError(
                                "storage ''class'' of ''{0}'' cannot be used with type of ''{1}''",
                                storageClass.value(), base_type);
                    }

                    if (min != null && compareNumbers(min, storageClass.min()) < 0) {
                        addError("''min'' constraint cannot be less than storage ''class'' min value");
                    }

                    if (max != null && compareNumbers(max, storageClass.max()) > 0) {
                        addError("''max'' constraint cannot be greater than storage ''class'' max value");
                    }
                }

                var minlen = mergedTypeDef.minlen().orElse(null);
                var maxlen = mergedTypeDef.maxlen().orElse(null);

                if (minlen != null || maxlen != null) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    switch (base_type) {
                        case IfaceSpec.TYPE_array:
                        case IfaceSpec.TYPE_data:
                            break;
                        case IfaceSpec.TYPE_string:
                            state.have_string_minmaxlen = true;
                            break;
                        case IfaceSpec.TYPE_map:
                            state.have_map_minmaxlen = true;
                            break;
                        default:
                            addError(
                                    "''minlen''/''maxlen'' is supported only for ''string'', ''array'', ''data'' and ''map''");
                    }

                    if (minlen != null && maxlen != null && minlen.compareTo(maxlen) > 0) {
                        addError("''minlen'' must not be greater than ''maxlen''");
                    }

                    if (minlen != null && minlen.compareTo(0) < 0) {
                        addError("''minlen'' cannot be less than 0");
                    }

                    if (maxlen != null && maxlen.compareTo(0) < 0) {
                        addError("''maxlen'' cannot be less than 0");
                    }
                }

                if (mergedTypeDef.regex().isPresent()) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    if (!IfaceSpec.TYPE_string.equals(base_type)) {
                        addError("''regex'' is supported only for ''string''");
                    }
                }

                if (mergedTypeDef.samples().isPresent()) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    state.have_string_samples = true;

                    if (!IfaceSpec.TYPE_string.equals(base_type)) {
                        addError("''samples'' is supported only for ''string''");
                    }

                    if (mergedTypeDef.regex().isPresent()) {
                        var re = Pattern.compile(mergedTypeDef.regex().get());

                        for (var sample : mergedTypeDef.samples().get()) {
                            if (!re.matcher(sample).matches()) {
                                addError("''samples'' matching failed for: ''{0}''", sample);
                            }
                        }
                    } else {
                        addError("''samples'' is supported only with ''regex'' constraint");
                    }
                }

                if (mergedTypeDef.fields().isPresent()) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    if (!IfaceSpec.TYPE_map.equals(base_type)) {
                        addError("''fields'' is supported only for ''map''");
                    }
                }

                var keytype = mergedTypeDef.keytype().orElse(null);

                if (keytype != null) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    for (var kt : buildBaseTypeVariants(keytype)) {
                        switch (kt.itemName()) {
                            case IfaceSpec.TYPE_string:
                            case IfaceSpec.TYPE_enum:
                                break;
                            default:
                                addError("''keytype'' base type can be either ''string'' or ``enum``");
                        }
                    }

                    switch (base_type) {
                        case IfaceSpec.TYPE_map:
                            state.have_map_keytype = true;
                            break;
                        default:
                            addError("''keytype'' is supported only for ''map''");
                    }
                }

                if (mergedTypeDef.elemtype().isPresent()) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    switch (base_type) {
                        case IfaceSpec.TYPE_map:
                            state.have_map_elemtype = true;
                            break;
                        case IfaceSpec.TYPE_array:
                            break;
                        default:
                            addError("''elemtype'' is supported only for ''map'' and ''array''");
                    }
                }

                if (mergedTypeDef.items().isPresent()) {
                    if (base_type == null) {
                        addError("type constraints are not allowed on type variation");
                        popContext();
                        return;
                    }

                    switch (base_type) {
                        case IfaceSpec.TYPE_enum:
                        case IfaceSpec.TYPE_set:
                            break;
                        default:
                            addError("''items'' is supported only for ''enum'' and ''set''");
                    }
                }

                if (base_type == null) {
                    popContext();
                    return;
                }

                switch (base_type) {
                    case IfaceSpec.TYPE_enum:
                    case IfaceSpec.TYPE_set:
                        if (!mergedTypeDef.items().isPresent()) {
                            addError("''enum'' and ''set'' require ''items''");
                        }
                        break;
                    case IfaceSpec.TYPE_map:
                        /*
                        Map is historically a free any-like type by default.
                        At least for FTN3 v1.*, it should remain this way.

                        if (!typeDef.fields().isPresent() && !typeDef.elemtype().isPresent()) {
                            addError("''map'' requires ''fields'' or ''elemtype''");
                        }
                        */
                        if (mergedTypeDef.fields().isPresent()) {
                            if (mergedTypeDef.keytype().isPresent()) {
                                addError("''map'' constraint ''fields'' cannot be used with ''keytype''");
                            }
                            if (mergedTypeDef.elemtype().isPresent()) {
                                addError("''map'' constraint ''fields'' cannot be used with ''elemtype''");
                            }
                            if (mergedTypeDef.minlen().isPresent()) {
                                addError("''map'' constraint ''fields'' cannot be used with ''minlen''");
                            }
                            if (mergedTypeDef.maxlen().isPresent()) {
                                addError("''map'' constraint ''fields'' cannot be used with ''maxlen''");
                            }
                        }
                        break;
                    case IfaceSpec.TYPE_decimal:
                    case IfaceSpec.TYPE_datetime:
                        if (!mergedTypeDef.storageClass().isPresent()) {
                            addError("''TYPE_decimal'' require ''class''");
                        }
                        break;
                    default:
                }

                popContext();
            });
        });
        spec.funcs().ifPresent(funcs -> {
            funcs.forEach((funcName, funcDef) -> {
                pushFuncContext(funcDef);

                if (funcDef.maxreqsize().isPresent() || funcDef.maxrspsize().isPresent()) {
                    state.have_maxreqrspsize = true;
                }
                funcDef.params().ifPresent(params -> {
                    params.forEach((paramName, paramDef) -> {
                        inspect_type.accept(paramDef.type());
                    });
                });
                funcDef.resultVars().ifPresent(resultVars -> {
                    resultVars.forEach((resName, resDef) -> {
                        inspect_type.accept(resDef.type());
                    });
                });
                funcDef.result().ifPresent(r -> {
                    state.have_result_type = true;

                    inspect_type.accept(r.type());
                });
                if (funcDef.rawupload() && funcDef.params().isPresent()) {
                    addError("prop ''rawupload'' cannot be used with ''params''");
                }
                if (funcDef.rawresult()
                        && (funcDef.resultVars().isPresent() || funcDef.result().isPresent())) {
                    addError("prop ''rawresult'' cannot be used with ''result''");
                }
                if (funcDef.seclvl().isPresent()) {
                    state.have_seclvl = true;
                }
                if (funcDef.heavy()) {
                    state.have_heavy = true;
                }
                if (funcDef.isEvent()) {
                    state.have_events = true;

                    if (funcDef.resultVars().isPresent() || funcDef.result().isPresent()) {
                        addError("prop ''result'' is not allowed for events");
                    }

                    if (funcDef.rawupload()) {
                        addError("prop ''rawupload'' is not allowed for events");
                    }

                    if (funcDef.rawresult()) {
                        addError("prop ''rawresult'' is not allowed for events");
                    }

                    if (funcDef.throwsList().isPresent()) {
                        addError("prop ''throws'' is not allowed for events");
                    }

                    if (funcDef.maxrspsize().isPresent()) {
                        addError("prop ''maxrspsize'' is not allowed for events");
                    }
                }

                popContext();
            });
        });

        // ---
        if (ftn3minor < 10) {
            // type variations support in detailed "fields", "elemtype", "params", and "result"
            // definitions.
            // NOTE: skip validation, it is not reflected in object tree properly

            if (state.have_map_minmaxlen) {
                addError("''minlen''/''maxlen'' for ''map'' type requires FTN3 rev 1.10 or above");
            }

            if (state.have_string_samples) {
                addError("''samples'' type constraint requires FTN3 rev 1.10 or above");
            }

            if (state.have_events) {
                addError("''events'' section requires FTN3 rev 1.10 or above");
            }

            if (type_names.contains(IfaceSpec.TYPE_data)
                    && (!spec.requires().isPresent()
                            || !spec.requires().get().contains(IfaceSpec.REQUIRE_BinaryData))) {
                addError("''data'' binary type requires ''BinaryData'' constraint before FTN3 rev 1.10");
            }

            if (type_names.contains(IfaceSpec.TYPE_decimal)) {
                addError("''decimal'' type requires FTN3 rev 1.10 or above");
            }

            if (state.have_map_keytype) {
                addError("''keytype'' in ''map'' requires FTN3 rev 1.10 or above");
            }
        }

        if (ftn3minor < 9) {
            if (type_names.contains(IfaceSpec.TYPE_data)) {
                addError("''data'' type requires FTN3 rev 1.9 or above");
            }
            spec.requires().ifPresent((r) -> {
                if (r.contains(IfaceSpec.REQUIRE_BinaryData)) {
                    addError("''BinaryData'' constraint requires FTN3 rev 1.9 or above");
                }
            });
        }

        if (ftn3minor < 8) {
            if (state.have_maxreqrspsize) {
                addError("''maxreqsize''/''maxrspsize'' requires FTN3 rev 1.8 or above");
            }
        }

        if (ftn3minor < 7) {
            if (state.have_result_type) {
                addError("result type instead of result variables requires FTN3 rev 1.7 or above");
            }
        }

        if (ftn3minor < 6) {
            if (state.have_type_variations) {
                addError("type variation requires FTN3 rev 1.6 or above");
            }
            if (state.have_map_elemtype) {
                addError("''elemtype'' in ''map'' requires FTN3 rev 1.6 or above");
            }
            if (type_names.contains(IfaceSpec.TYPE_enum)) {
                addError("''enum'' type requires FTN3 rev 1.6 or above");
            }
            if (type_names.contains(IfaceSpec.TYPE_set)) {
                addError("''set'' type requires FTN3 rev 1.6 or above");
            }
        }

        if (ftn3minor < 5) {
            if (state.have_string_minmaxlen) {
                addError("''minlen''/''maxlen'' for ''string''' type requires FTN3 rev 1.5 or above");
            }
        }

        if (ftn3minor < 3) {
            if (state.have_seclvl) {
                addError("''seclvl'' requires FTN3 rev 1.3 or above");
            }
        }

        if (ftn3minor < 2) {
            spec.requires().ifPresent((r) -> {
                if (r.contains(IfaceSpec.REQUIRE_MessageSignature)) {
                    addError("''MessageSignature'' constraint requires FTN3 rev 1.2 or above");
                }
            });
        }

        if (ftn3minor < 1) {
            if (spec.ftn3rev().isPresent()) {
                addError("''ftn3rev'' requires FTN3 rev 1.1 or above");
            }
            if (spec.types().isPresent()) {
                addError("''types'' requires FTN3 rev 1.1 or above");
            }
            if (spec.imports().isPresent()) {
                addError("''imports'' requires FTN3 rev 1.1 or above");
            }
            if (type_names.contains(IfaceSpec.TYPE_any)) {
                addError("''any'' type requires FTN3 rev 1.1 or above");
            }
            spec.requires().ifPresent((r) -> {
                if (r.contains(IfaceSpec.REQUIRE_BiDirectChannel)) {
                    addError("''BiDirectChannel'' constraint requires FTN3 rev 1.1 or above");
                }
            });
            if (state.have_heavy) {
                addError("''heavy'' requires FTN3 rev 1.1 or above");
            }
        }

        validateSignature(spec);

        return outErrors.isEmpty();
    }

    /**
     * Compare Number types
     * @param a left
     * @param b right
     * @return standard compareTo() convention
     */
    int compareNumbers(Number a, Number b) {
        // There are more advanced techniques handling NaN and Infinity of floating
        // point types, but this is out of scope of the spec.
        // Another custom type without corresponding constraints should be used
        // to override such instead.
        BigDecimal bigA;
        BigDecimal bigB;

        if (a instanceof BigDecimal ba) {
            bigA = ba;
        } else {
            bigA = new BigDecimal(a.toString());
        }

        if (b instanceof BigDecimal bb) {
            bigB = bb;
        } else {
            bigB = new BigDecimal(b.toString());
        }

        return bigA.compareTo(bigB);
    }

    /**
     * Check compatibility of derived spec against its base.
     * The same rules apply for inheritance and for minor version increment.
     * See FTN3 v1.10 section 2.3.1. Derived and Base interface compatibility rules
     *
     * @param derived the spec to check.
     * @param base the base spec.
     * @param partial do partial for inherit/import or full for previous version.
     * @return true if compatible
     */
    private boolean checkCompat(IfaceSpec derived, IfaceSpec base, boolean partial) {
        pushContext(MessageFormat.format("compat[{0}]", base.ifacever()));

        if (partial) {
            derived.funcs().ifPresent(funcs -> checkFuncsCompat(funcs, base));
        } else {
            var allFuncs = new LinkedHashMap<String, IfaceSpec.Func>();
            var missingFuncs = new HashSet<String>();

            base.<Object>traverse((s) -> {
                s.funcs().ifPresent((funcs) -> {
                    missingFuncs.addAll(funcs.keySet());
                });
                return null;
            });
            derived.<Object>traverse((s) -> {
                s.funcs().ifPresent((funcs) -> {
                    missingFuncs.removeAll(funcs.keySet());
                    funcs.forEach(allFuncs::putIfAbsent);
                });
                return null;
            });

            missingFuncs.forEach(funcName -> addError("missing derived func: ''{0}''", funcName));
            checkFuncsCompat(allFuncs, base);
        }

        base.requires().ifPresent(baseConstraints -> {
            var requiredConstraints = new HashSet<String>(baseConstraints);
            derived.requires().ifPresent(constraints -> {
                requiredConstraints.removeAll(constraints);
            });
            requiredConstraints.forEach((constraint) -> {
                addError("missing base ''requires'' in derived: ''{0}''", constraint);
            });
        });

        popContext();

        return outErrors.isEmpty();
    }

    /**
     * Check the derived type is compatible with the base type.
     * The check can be done in reverse for result types
     *
     * @param derived derived type.
     * @param base base type.
     * @param inResult if it is the result type check.
     * @return true if compatible types
     */
    private boolean checkTypeCompat(IfaceSpec.Type derived, IfaceSpec.Type base, boolean inResult) {
        if (derived == base) {
            return true;
        }

        var baseTypeVariants = buildBaseTypeVariants(base);
        var derivedTypeVariants = buildBaseTypeVariants(derived);
        var localErrors = new ArrayList<String>();

        next_type:
        for (var baseType : baseTypeVariants) {
            var bakErrors = outErrors;

            try {
                localErrors.clear();
                outErrors = localErrors;

                for (var derivedType : derivedTypeVariants) {
                    var baseBuiltinType = baseType.itemName();
                    var derivedBuiltinType = derivedType.itemName();

                    if (derivedBuiltinType.equals(IfaceSpec.TYPE_any)) {
                        // Compatible
                        localErrors.clear();
                        continue next_type;
                    }

                    if (!baseBuiltinType.equals(derivedBuiltinType)) {
                        // Try next variant
                        continue;
                    }

                    var check_minmax = false;
                    var check_minmaxlen = false;
                    var check_regex = false;
                    var check_fields = false;
                    var check_items = false;
                    var check_keytype = false;
                    var check_elemtype = false;
                    var check_class = false;

                    switch (baseBuiltinType) {
                        case IfaceSpec.TYPE_array:
                            check_elemtype = true;
                            check_minmaxlen = true;
                            break;
                        case IfaceSpec.TYPE_data:
                            check_minmaxlen = true;
                            break;
                        case IfaceSpec.TYPE_map:
                            check_fields = true;
                            check_keytype = true;
                            check_elemtype = true;
                            check_minmaxlen = true;
                            break;
                        case IfaceSpec.TYPE_integer:
                        case IfaceSpec.TYPE_number:
                        case IfaceSpec.TYPE_decimal:
                            check_minmax = true;
                            check_class = true;
                            break;
                        case IfaceSpec.TYPE_enum:
                        case IfaceSpec.TYPE_set:
                            check_items = true;
                            check_class = true;
                            break;
                        case IfaceSpec.TYPE_string:
                            check_minmaxlen = true;
                            check_regex = true;
                            break;
                        default:
                            addError("unsupported builtin type ''{0}''", baseBuiltinType);
                            assert (false);
                    }

                    var check_failed = false;
                    var typeRef = inResult ? "original" : "derived";

                    if (check_minmax) {
                        var baseMin = baseType.min().orElse(null);
                        var baseMax = baseType.max().orElse(null);
                        var derivedMin = derivedType.min().orElse(null);
                        var derivedMax = derivedType.max().orElse(null);

                        if (baseMin == null) {
                            if (derivedMin != null) {
                                addError("{0} type has ''min'' constraint", typeRef);
                                check_failed = true;
                            }
                        } else if (derivedMin != null) {
                            if (compareNumbers(baseMin, derivedMin) < 0) {
                                addError("{0} type has more restrictive ''min''", typeRef);
                                check_failed = true;
                            }
                        }

                        if (baseMax == null) {
                            if (derivedMax != null) {
                                addError("{0} type has ''max'' constraint", typeRef);
                                check_failed = true;
                            }
                        } else if (derivedMax != null) {
                            if (compareNumbers(baseMax, derivedMax) > 0) {
                                addError("{0} type has more restrictive ''max''", typeRef);
                                check_failed = true;
                            }
                        }
                    }

                    if (check_class) {
                        // Storage Class must be present in validated specs
                        var baseStorageClass = baseType.storageClass().get();
                        var derivedStorageClass = derivedType.storageClass().get();

                        if (!baseStorageClass.equals(derivedStorageClass)) {
                            addError(
                                    "storage ''class'' mismatch ''{0}'' = ''{1}''",
                                    baseStorageClass.value(), derivedStorageClass.value());
                            check_failed = true;
                        }
                    }

                    if (check_minmaxlen) {
                        var baseMinLen = baseType.minlen().orElse(null);
                        var baseMaxLen = baseType.maxlen().orElse(null);
                        var derivedMinLen = derivedType.minlen().orElse(null);
                        var derivedMaxLen = derivedType.maxlen().orElse(null);

                        if (baseMinLen == null) {
                            if (derivedMinLen != null) {
                                addError("{0} type has ''minlen'' constraint", typeRef);
                                check_failed = true;
                            }
                        } else if (derivedMinLen != null) {
                            if (baseMinLen.compareTo(derivedMinLen) < 0) {
                                addError("{0} type has more restrictive ''minlen''", typeRef);
                                check_failed = true;
                            }
                        }

                        if (baseMaxLen == null) {
                            if (derivedMaxLen != null) {
                                addError("{0} type has ''maxlen'' constraint", typeRef);
                                check_failed = true;
                            }
                        } else if (derivedMaxLen != null) {
                            if (baseMaxLen.compareTo(derivedMaxLen) > 0) {
                                addError("{0} type has more restrictive ''maxlen''", typeRef);
                                check_failed = true;
                            }
                        }
                    }

                    if (check_regex) {
                        var baseRegex = baseType.regex().orElse(null);
                        var derivedRegex = derivedType.regex().orElse(null);
                        var baseSamples = baseType.samples().orElse(null);

                        if (derivedRegex != null) {
                            if (baseRegex == null) {
                                addError("{0} type has ''regex'' constraint", typeRef);
                                check_failed = true;
                            }
                            if (baseSamples != null) {
                                var re = Pattern.compile(derivedRegex);

                                for (var sample : baseSamples) {
                                    if (!re.matcher(sample).matches()) {
                                        addError(
                                                "base ''samples'' failed matching derived ``regex` for: ''{0}''",
                                                sample);
                                        check_failed = true;
                                    }
                                }
                            }
                        }
                    }

                    if (check_fields) {
                        var baseFields = baseType.fields().orElse(null);
                        var derivedTypeFields = derivedType.fields().orElse(null);

                        if (baseFields == null) {
                            if (derivedTypeFields != null) {
                                addError("{0} type has ''fields'' constraint", typeRef);
                                check_failed = true;
                            }
                        } else if (derivedTypeFields != null) {
                            var newFields = new HashSet<String>(derivedTypeFields.keySet());

                            for (var entry : baseFields.entrySet()) {
                                var fieldName = entry.getKey();
                                var baseFieldDef = entry.getValue();

                                newFields.remove(fieldName);

                                var derivedFieldDef = derivedTypeFields.get(fieldName);

                                if (derivedFieldDef != null) {
                                    if (!inResult && baseFieldDef.optional() && !derivedFieldDef.optional()) {
                                        addError("{0} type ''{1}'' field must be also optional", typeRef, fieldName);
                                        check_failed = true;
                                    }

                                    if (derivedFieldDef.itemOrder() != baseFieldDef.itemOrder()) {
                                        addError(
                                                "field order mismatch: ''{0}'' ! ''{1}''",
                                                derivedFieldDef.itemOrder(), baseFieldDef.itemOrder());
                                        check_failed = true;
                                    }

                                    if (!checkTypeCompat(derivedFieldDef.type(), baseFieldDef.type(), inResult)) {
                                        check_failed = true;
                                    }
                                } else if (!inResult) {
                                    addError("{0} type is missing ''{1}'' field", typeRef, fieldName);
                                    check_failed = true;
                                }
                                // else pass

                            }

                            if (!inResult) {
                                for (var fieldName : newFields) {
                                    if (!derivedTypeFields.get(fieldName).optional()) {
                                        addError("{0} type ''{1}'' field must be optional", typeRef, fieldName);
                                        check_failed = true;
                                    }
                                }
                            }
                        }
                    }

                    if (check_items) {
                        var baseItems = baseType.items().orElse(null);
                        var derivedItems = derivedType.items().orElse(null);

                        // Backward compatibility must fail on load, if enum or
                        // set has no items.
                        assert (baseItems != null);
                        assert (derivedItems != null);

                        var missingItems = new HashSet<TransitSpec.Value>();
                        missingItems.addAll(baseItems);
                        missingItems.removeAll(derivedItems);

                        if (!missingItems.isEmpty()) {
                            missingItems.forEach(
                                    item -> addError("{0} type is missing `items` entry: ''{1}''", typeRef, item));
                            check_failed = true;
                        } else if (!baseItems.equals(derivedItems.subList(0, baseItems.size()))) {
                            addError("{0} interface has different order of ''items''", typeRef);
                            check_failed = true;
                        }
                    }

                    if (check_keytype) {
                        var baseKey = baseType.keytype().orElse(IfaceSpecRI.Type.TypeString);
                        var derivedKey = derivedType.keytype().orElse(null);

                        if (derivedKey != null) {
                            pushContext("keytype");
                            if (!checkTypeCompat(derivedKey, baseKey, inResult)) {
                                check_failed = true;
                            }
                            popContext();
                        }
                    }

                    if (check_elemtype) {
                        var baseElem = baseType.elemtype().orElse(null);
                        var derivedElem = derivedType.elemtype().orElse(null);

                        if (baseElem == null) {
                            if (derivedElem != null) {
                                addError("{0} type has restrictive ''elemtype''", typeRef);
                                check_failed = true;
                            }
                        } else if (derivedElem != null) {
                            pushContext("elemtype");
                            if (!checkTypeCompat(derivedElem, baseElem, inResult)) {
                                check_failed = true;
                            }
                            popContext();
                        }
                    }

                    if (!check_failed) {
                        // Compatible
                        localErrors.clear();
                        continue next_type;
                    }
                }
            } finally {
                bakErrors.addAll(outErrors);
                outErrors = bakErrors;
            }

            addError("not compatible base type");
            // addError("not compatible base type: ''{0}''", baseType);
            return false;
        }

        return true;
    }

    /**
     * Walk deep into the type and build separate variants based on type
     * variations, if any.
     * @param type root of a possible custom type tree
     * @return list of all type variants
     */
    private List<IfaceSpecRI.Type> buildBaseTypeVariants(IfaceSpec.Type type) {
        if (type instanceof IfaceSpecRI.Type typeRI && typeRI.mergedTypes().isPresent()) {
            return typeRI.mergedTypes().get();
        }

        var res = new ArrayList<IfaceSpecRI.Type>();

        var state = new Object() {
            ArrayDeque<IfaceSpec.Type> chain = new ArrayDeque<>();

            void walk(IfaceSpec.Type currType) {
                chain.addLast(currType);

                var parentType = currType.type();

                if (parentType.isPresent()) {
                    walk(parentType.get());
                    chain.removeLast();
                    return;
                }

                var parentVariation = currType.variation();

                if (parentVariation.isPresent()) {
                    parentVariation.get().forEach(this::walk);
                    chain.removeLast();
                    return;
                }

                Number min = null;
                Number max = null;
                TransitSpec.StorageClass storageClass = null;
                Integer minlen = null;
                Integer maxlen = null;
                String regex = null;
                Set<String> samples = null;
                Map<String, IfaceSpec.Type.Field> fields = null;
                IfaceSpec.Type keytype = null;
                IfaceSpec.Type elemtype = null;
                List<TransitSpec.Value> items = null;

                // Type compatibility is based on the synthetic result,
                // meaning that derived type can override attributes completely.
                //
                // Therefore, nested type variation in enumtype and fields types
                // do not generate a type alternative at this point.
                // ---
                for (var t : chain) {
                    if (min == null && t.min().isPresent()) {
                        min = t.min().get();
                    }
                    if (max == null && t.max().isPresent()) {
                        max = t.max().get();
                    }
                    if (storageClass == null && t.storageClass().isPresent()) {
                        storageClass = t.storageClass().get();
                    }
                    if (minlen == null && t.minlen().isPresent()) {
                        minlen = t.minlen().get();
                    }
                    if (maxlen == null && t.maxlen().isPresent()) {
                        maxlen = t.maxlen().get();
                    }
                    if (regex == null && t.regex().isPresent()) {
                        regex = t.regex().get();
                    }
                    if (samples == null && t.samples().isPresent()) {
                        samples = t.samples().get();
                    }
                    if (keytype == null && t.keytype().isPresent()) {
                        keytype = t.keytype().get();
                    }
                    if (elemtype == null && t.elemtype().isPresent()) {
                        elemtype = t.elemtype().get();
                    }
                    if (fields == null && t.fields().isPresent()) {
                        fields = t.fields().get();
                    }
                    if (items == null && t.items().isPresent()) {
                        items = t.items().get();
                    }
                }

                // ---
                res.add(new IfaceSpecRI.Type(
                        null,
                        currType.itemName(),
                        -1,
                        Optional.empty(),
                        Optional.ofNullable(min),
                        Optional.ofNullable(max),
                        Optional.ofNullable(storageClass),
                        Optional.ofNullable(minlen),
                        Optional.ofNullable(maxlen),
                        Optional.ofNullable(regex),
                        Optional.ofNullable(samples),
                        Optional.ofNullable(keytype),
                        Optional.ofNullable(elemtype),
                        Optional.ofNullable(fields),
                        Optional.ofNullable(items),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty()));
                chain.removeLast();
            }
        };

        state.walk(type);
        return Collections.unmodifiableList(res);
    }

    /**
     * Check compatibility of derived spec against its base.
     *
     * @param funcs the funcs of the derived spec.
     * @param base the base spec.
     */
    private void checkFuncsCompat(Map<String, IfaceSpec.Func> funcs, IfaceSpec base) {
        funcs.forEach((funcName, funcDef) -> {
            var baseFunc = base.lookupFunc(funcName).orElse(null);

            if (baseFunc == null) {
                return;
            }

            pushFuncContext(funcDef);

            baseFunc.params().ifPresent((baseParams) -> {
                var params = funcDef.params().orElse(null);

                if (params == null) {
                    addError("''params'' is missing in the derived specs");
                    return;
                }

                baseParams.forEach((paramName, baseParamDef) -> {
                    pushContext(MessageFormat.format("params[{0}]", paramName));

                    var paramDef = params.get(paramName);

                    if (paramDef == null) {
                        addError("missing derived parameter");
                    } else {
                        if (paramDef.itemOrder() != baseParamDef.itemOrder()) {
                            addError(
                                    "item order mismatch: ''{0}'' != ''{1}''",
                                    paramDef.itemOrder(), baseParamDef.itemOrder());
                        }

                        baseParamDef.defaultValue().ifPresent((baseDefValue) -> {
                            if (!paramDef.defaultValue().isPresent()) {
                                addError("param must have default value");
                            }

                            // the default value itself is not to be compared!
                        });

                        checkTypeCompat(paramDef.type(), baseParamDef.type(), false);
                    }

                    popContext();
                });
            });
            funcDef.params().ifPresent((params) -> {
                var newParams = new HashSet<String>(params.keySet());
                baseFunc.params().ifPresent((baseParams) -> {
                    newParams.removeAll(baseParams.keySet());
                });

                newParams.forEach(paramName -> {
                    if (!params.get(paramName).defaultValue().isPresent()) {
                        addError("param ''{0}'' must have default value", paramName);
                    }
                });
            });

            baseFunc.resultVars().ifPresent((baseResults) -> {
                var resultVars = funcDef.resultVars().orElse(null);

                if (resultVars == null) {
                    addError("''result'' variables are missing in the derived specs");
                    return;
                }

                baseResults.forEach((resultName, baseResultDef) -> {
                    pushContext(MessageFormat.format("result[{0}]", resultName));

                    var resultDef = resultVars.get(resultName);

                    if (resultDef == null) {
                        addError("missing derived result variable");
                    } else {
                        if (resultDef.itemOrder() != baseResultDef.itemOrder()) {
                            addError(
                                    "item order mismatch: ''{0}'' != ''{1}''",
                                    resultDef.itemOrder(), baseResultDef.itemOrder());
                        }

                        // Reverse order check!
                        checkTypeCompat(baseResultDef.type(), resultDef.type(), true);
                    }

                    popContext();
                });
            });

            baseFunc.result().ifPresent((baseResultDef) -> {
                var resultDef = funcDef.result().orElse(null);

                if (resultDef == null) {
                    addError("''result'' value is missing in the derived specs");
                } else {
                    pushContext("result");

                    // Reverse order check!
                    checkTypeCompat(baseResultDef.type(), resultDef.type(), true);

                    popContext();
                }
            });

            baseFunc.maxreqsize().ifPresent((baseMaxreqsize) -> {
                var maxreqsize = funcDef.maxreqsize();

                if (!maxreqsize.isPresent()) {
                    addError("''maxreqsize'' is missing in derived");
                } else if (baseMaxreqsize > maxreqsize.get()) {
                    addError("''maxreqsize'' is smaller in derived");
                }
            });
            // else allow introduction of 'maxreqsize'

            baseFunc.maxrspsize().ifPresent((baseMaxrspsize) -> {
                var maxrspsize = funcDef.maxrspsize();

                if (!maxrspsize.isPresent()) {
                    addError("''maxrspsize'' is missing in derived");
                } else if (baseMaxrspsize < maxrspsize.get()) {
                    addError("''maxrspsize'' is larger in derived");
                }
            });
            // else allow introduction of 'maxrspsize'

            if (baseFunc.rawupload() != funcDef.rawupload()) {
                addError("''rawupload'' mismatch");
            }

            if (baseFunc.rawresult() != funcDef.rawresult()) {
                addError("''rawresult'' mismatch");
            }

            baseFunc.seclvl().ifPresent((baseSeclvl) -> {
                var seclvl = funcDef.seclvl();

                if (!seclvl.isPresent()) {
                    addError("''seclvl'' is missing in derived");
                } else if (!baseSeclvl.equals(seclvl.get())) {
                    addError("''seclvl'' mismatch in derived: ''{0}'' != ''{1}''", baseSeclvl, seclvl.get());
                }
            });

            if (baseFunc.isEvent() && !funcDef.isEvent()) {
                addError("the original function is in ''events'' section");
            }

            popContext();
        });
    }

    /**
     * {@inheritDoc}
     */
    public boolean checkBackwardCompat(IfaceSpec spec, Consumer<List<String>> onErrors) {
        reset();

        try {
            var version = spec.version();
            var minor = version.minor();

            if (minor == 0) {
                return true;
            }

            var prevIfaceVer = MessageFormat.format(
                    "{0}:{1}.{2}", spec.iface(), Integer.toString(version.major()), Integer.toString(minor - 1));
            var prevSpec = loadDependency(prevIfaceVer);

            if (prevSpec == null) {
                addError("Failed to load the previous minor spec: ''{0}''", prevIfaceVer);
                return false;
            }

            return checkCompat(spec, prevSpec, false);
        } finally {
            if ((onErrors != null) && !outErrors.isEmpty()) {
                onErrors.accept(outErrors);
            }

            outErrors = null;
        }
    }

    /** Prefix for integrity signatures */
    private String INTEGRITY_SIG = "FTNSIG:S256:";

    /**
     * Create signature for the given spec metadata
     * @param spec iface spec object
     * @return content for the "sig" field.
     */
    private String createSignature(IfaceSpec spec) {
        var sb = new StringBuilder();
        sb.append(INTEGRITY_SIG);
        sb.append(createSpecHash(spec));
        return sb.toString();
    }

    /**
     * Validate spec signature
     * @param spec iface spec object
     */
    private void validateSignature(IfaceSpec spec) {
        var sig = spec.sig().orElse("");

        if (!sig.startsWith(INTEGRITY_SIG)) {
            addError("Unsupported spec signature type");
            return;
        }

        var sigHash = sig.substring(INTEGRITY_SIG.length());
        var specHash = createSpecHash(spec);

        if (!sigHash.equals(specHash)) {
            addError("Spec hash mismatches computed hash");
        }
    }

    /**
     * Create signature for the given spec metadata
     * @param spec iface spec object
     * @return raw hash in Base64
     */
    private String createSpecHash(IfaceSpec spec) {
        var json = dumpSpec(spec, true);

        try {
            var hash = MessageDigest.getInstance("SHA-256").digest(json.getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().encodeToString(hash).replace("=", "");
        } catch (Exception ex) {
            throw new Error(Error.InternalError, ex);
        }
    }

    /**
     * {@InheritDoc}
     */
    @Override
    public Optional<String> dump(IfaceSpec spec, Consumer<List<String>> onErrors) {
        reset();

        try {
            return Optional.ofNullable(dumpSpec(spec, false));
        } finally {
            if ((onErrors != null) && !outErrors.isEmpty()) {
                onErrors.accept(outErrors);
            }

            outErrors = null;
        }
    }

    /**
     * Dump a compiled spec to JSON
     * @param spec iface spec object
     * @param forSignature if this is for signature generation
     * @return JSON
     */
    private String dumpSpec(IfaceSpec spec, boolean forSignature) {
        try (var buf = new CharArrayWriter();
                var g = jsonFactory.createGenerator(getObjectWriteContext(!forSignature), buf)) {
            g.writeStartObject();
            // ---
            var compiledSpec =
                    spec.ftn3rev().isPresent() && spec.ftn3rev().get().minor() >= 10;
            BiConsumer<String, IfaceSpec.Type> writeTypeRef = (prop, typeDef) -> {
                if (typeDef.itemName() != null) {
                    g.writeStringProperty(prop, typeDef.itemName());
                } else {
                    g.writeArrayPropertyStart(prop);
                    for (var t : typeDef.variation().get()) {
                        g.writeString(t.itemName());
                    }
                    g.writeEndArray();
                }
            };
            BiConsumer<String, Number> writeNumber = (prop, num) -> {
                if (num instanceof Integer s) {
                    g.writeNumberProperty(prop, s);
                } else if (num instanceof Long l) {
                    g.writeNumberProperty(prop, l);
                } else if (num instanceof Float f) {
                    g.writeNumberProperty(prop, f);
                } else if (num instanceof Double d) {
                    g.writeNumberProperty(prop, d);
                } else if (num instanceof BigDecimal bd) {
                    g.writeNumberProperty(prop, bd);
                }
            };

            g.writeStringProperty("iface", spec.iface());
            g.writeStringProperty("version", spec.version().text());
            spec.ftn3rev().ifPresent((v) -> g.writeStringProperty("ftn3rev", v.text()));
            spec.desc().ifPresent(v -> g.writeStringProperty("desc", v));
            spec.inherit().ifPresent(v -> g.writeStringProperty("inherit", v.ifacever()));
            spec.imports().ifPresent(imports -> {
                g.writeArrayPropertyStart("imports");
                for (var imp : imports) {
                    g.writeString(imp.ifacever());
                }
                g.writeEndArray();
            });

            spec.types().ifPresent((types) -> {
                g.writeObjectPropertyStart("types");
                types.forEach((typeName, typeDef) -> {
                    if (!compiledSpec && typeDef.variation().isPresent()) {
                        g.writeArrayPropertyStart(typeName);
                        for (var t : typeDef.variation().get()) {
                            g.writeString(t.itemName());
                        }
                        g.writeEndArray();

                        return;
                    }

                    g.writeObjectPropertyStart(typeName);

                    if (compiledSpec) {
                        g.writeNumberProperty("itemOrder", typeDef.itemOrder());
                    }

                    typeDef.type().ifPresent(t -> g.writeStringProperty("type", t.itemName()));
                    typeDef.variation().ifPresent(variation -> {
                        g.writeArrayPropertyStart("type");
                        for (var t : variation) {
                            g.writeString(t.itemName());
                        }
                        g.writeEndArray();
                    });

                    typeDef.min().ifPresent(v -> writeNumber.accept("min", v));
                    typeDef.max().ifPresent(v -> writeNumber.accept("max", v));
                    typeDef.storageClass().ifPresent(v -> g.writeStringProperty("class", v.value()));
                    typeDef.minlen().ifPresent(v -> writeNumber.accept("minlen", v));
                    typeDef.maxlen().ifPresent(v -> writeNumber.accept("maxlen", v));
                    typeDef.regex().ifPresent(v -> g.writeStringProperty("regex", v));
                    typeDef.samples().ifPresent(samples -> {
                        g.writeArrayPropertyStart("samples");
                        for (var s : samples) {
                            g.writeString(s);
                        }
                        g.writeEndArray();
                    });
                    typeDef.elemtype().ifPresent(elemtype -> {
                        writeTypeRef.accept("elemtype", elemtype);
                    });
                    typeDef.keytype().ifPresent(keytype -> {
                        writeTypeRef.accept("keytype", keytype);
                    });
                    typeDef.fields().ifPresent(fields -> {
                        g.writeObjectPropertyStart("fields");

                        fields.forEach((fieldName, fieldDef) -> {
                            g.writeObjectPropertyStart(fieldName);

                            if (compiledSpec) {
                                g.writeNumberProperty("itemOrder", fieldDef.itemOrder());
                            }

                            writeTypeRef.accept("type", fieldDef.type());

                            if (fieldDef.optional()) {
                                g.writeBooleanProperty("optional", true);
                            }

                            fieldDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                            g.writeEndObject();
                        });

                        g.writeEndObject();
                    });
                    typeDef.items().ifPresent(items -> {
                        g.writeArrayPropertyStart("items");
                        for (var v : items) {
                            writeValue(g, v);
                        }
                        g.writeEndArray();
                    });

                    typeDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                    g.writeEndObject();
                });
                g.writeEndObject();
            });
            spec.funcs().ifPresent((allFuncs) -> {
                var events = allFuncs.entrySet().stream()
                        .filter(v -> v.getValue().isEvent())
                        .collect(Collectors.toList());
                var funcs = allFuncs.entrySet().stream()
                        .filter(v -> !v.getValue().isEvent())
                        .collect(Collectors.toList());

                if (!events.isEmpty()) {
                    g.writeObjectPropertyStart("events");

                    events.forEach((funcEntry) -> {
                        var funcName = funcEntry.getKey();
                        var funcDef = funcEntry.getValue();

                        g.writeObjectPropertyStart(funcName);

                        if (compiledSpec) {
                            g.writeNumberProperty("itemOrder", funcDef.itemOrder());
                        }

                        funcDef.params().ifPresent(params -> {
                            g.writeObjectPropertyStart("params");

                            params.forEach((paramName, paramDef) -> {
                                g.writeObjectPropertyStart(paramName);

                                if (compiledSpec) {
                                    g.writeNumberProperty("itemOrder", paramDef.itemOrder());
                                }

                                writeTypeRef.accept("type", paramDef.type());

                                paramDef.defaultValue().ifPresent(v -> {
                                    g.writeName("default");
                                    writeValue(g, v);
                                });

                                paramDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                                g.writeEndObject();
                            });

                            g.writeEndObject();
                        });

                        if (funcDef.heavy()) {
                            g.writeBooleanProperty("heavy", true);
                        }
                        funcDef.maxreqsize().ifPresent(v -> g.writeStringProperty("maxreqsize", sizeToString(v)));
                        funcDef.seclvl().ifPresent(v -> g.writeStringProperty("seclvl", v));
                        funcDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                        g.writeEndObject();
                    });

                    g.writeEndObject();
                }

                if (!funcs.isEmpty()) {
                    g.writeObjectPropertyStart("funcs");

                    funcs.forEach((funcEntry) -> {
                        var funcName = funcEntry.getKey();
                        var funcDef = funcEntry.getValue();

                        g.writeObjectPropertyStart(funcName);

                        if (compiledSpec) {
                            g.writeNumberProperty("itemOrder", funcDef.itemOrder());
                        }

                        funcDef.params().ifPresent(params -> {
                            g.writeObjectPropertyStart("params");

                            params.forEach((paramName, paramDef) -> {
                                g.writeObjectPropertyStart(paramName);

                                if (compiledSpec) {
                                    g.writeNumberProperty("itemOrder", paramDef.itemOrder());
                                }

                                writeTypeRef.accept("type", paramDef.type());

                                paramDef.defaultValue().ifPresent(v -> {
                                    g.writeName("default");
                                    writeValue(g, v);
                                });

                                paramDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                                g.writeEndObject();
                            });

                            g.writeEndObject();
                        });

                        funcDef.resultVars().ifPresent(resultVars -> {
                            g.writeObjectPropertyStart("result");

                            resultVars.forEach((resName, resDef) -> {
                                g.writeObjectPropertyStart(resName);

                                if (compiledSpec) {
                                    g.writeNumberProperty("itemOrder", resDef.itemOrder());
                                }

                                writeTypeRef.accept("type", resDef.type());

                                resDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                                g.writeEndObject();
                            });

                            g.writeEndObject();
                        });

                        funcDef.result().ifPresent(resDef -> {
                            writeTypeRef.accept("result", resDef.type());
                        });

                        if (funcDef.rawupload()) {
                            g.writeBooleanProperty("rawupload", true);
                        }

                        if (funcDef.rawresult()) {
                            g.writeBooleanProperty("rawresult", true);
                        }

                        funcDef.throwsList().ifPresent(throwsList -> {
                            g.writeArrayPropertyStart("throws");
                            for (var t : throwsList) {
                                g.writeString(t);
                            }
                            g.writeEndArray();
                        });

                        if (funcDef.heavy()) {
                            g.writeBooleanProperty("heavy", true);
                        }

                        funcDef.maxreqsize().ifPresent(v -> g.writeStringProperty("maxreqsize", sizeToString(v)));
                        funcDef.maxrspsize().ifPresent(v -> g.writeStringProperty("maxrspsize", sizeToString(v)));
                        funcDef.seclvl().ifPresent(v -> g.writeStringProperty("seclvl", v));
                        funcDef.desc().ifPresent(v -> g.writeStringProperty("desc", v));

                        g.writeEndObject();
                    });

                    g.writeEndObject();
                }
            });

            spec.requires().ifPresent(requires -> {
                g.writeArrayPropertyStart("requires");
                for (var r : requires) {
                    g.writeString(r);
                }
                g.writeEndArray();
            });

            spec.sig().ifPresent(sig -> {
                if (compiledSpec && !forSignature) {
                    g.writeStringProperty("sig", sig);
                }
            });

            // ---
            g.writeEndObject();
            g.flush();
            return buf.toString();
        }
    }
}
