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

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.function.Consumer;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.SpecParser;
import org.futoin.api.spec.TransitSpec;
import org.futoin.api.spec.ValidationError;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.core.ObjectReadContext;
import tools.jackson.core.json.JsonFactory;

/**
 * Standalone spec parser and builder
 */
public final class SpecParserRI implements SpecParser {
    // ---
    /** Jackson factory */
    private final JsonFactory jsonFactory;

    /** loader callback */
    private final Loader loader;

    /** output errors */
    private List<ValidationError> outErrors;

    /** error context */
    private final List<String> context = new ArrayList<>();

    /** last added error */
    private ValidationError lastError = null;

    // ---
    /** iface name regex */
    private final Pattern ifaceRe = Pattern.compile(IfaceSpec.RE_IFACE);

    /** version regex */
    private final Pattern verRe = Pattern.compile(IfaceSpec.RE_VER);

    /** ty[e] name regex */
    private final Pattern typeRe = Pattern.compile(IfaceSpec.RE_TYPE);

    /** func name regex */
    private final Pattern funcRe = Pattern.compile(IfaceSpec.RE_FUNC);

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
     * Create a standalone specs parser. The instance can be re-used.
     * @param jsonFactory reusable instance
     * @param loader callback for dependency loading
     */
    public SpecParserRI(JsonFactory jsonFactory, Loader loader) {
        this.jsonFactory = jsonFactory;
        this.loader = loader;
    }

    /**
     * {@inheritDoc}
     */
    public IfaceSpec parse(String rawJson, List<ValidationError> outErrors) {
        this.outErrors = outErrors;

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

        try (var currentParser = jsonFactory.createParser(ObjectReadContext.empty(), rawJson)) {
            parser = currentParser;
            pushContext("spec");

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
                    case "funcs":
                        if (checkToken(JsonToken.START_OBJECT, "''{0}'' is not object", section)) {
                            funcs = parseFuncs();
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
                            for (token = parser.nextToken();
                                    token != JsonToken.END_ARRAY;
                                    token = parser.nextToken()) {
                                var importStr = parseStringItem(section);

                                if (importStr != null) {
                                    var importFace = loadDependency(importStr);

                                    if (importFace == null) {
                                        addError("Failed to load spec import:''{0}''", importStr);
                                    } else {
                                        imports.add(importFace);
                                    }
                                }
                            }

                            if (imports.isEmpty()) {
                                addError("prop ''{0}'' is empty", section);
                            }
                        } else {
                            parser.skipChildren();
                        }
                        break;
                    case "requires":
                        if (checkToken(JsonToken.START_ARRAY, "''{0}'' is not array", section)) {
                            requires = new LinkedHashSet<>();

                            for (token = parser.nextToken();
                                    token != JsonToken.END_ARRAY;
                                    token = parser.nextToken()) {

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
                    default:
                        addError("unknown FTN3 spec section: ''{0}''", section);
                        parser.skipChildren();
                }
            }

            token = parser.currentToken();
            checkToken(JsonToken.END_OBJECT, "missing end");
        } finally {
            popContext();
        }

        if (!outErrors.isEmpty()) {
            return null;
        }

        var ifacever = MessageFormat.format("{0}:{1}", iface, version);
        var spec =
                new IfaceSpecRI(
                        ifacever,
                        iface,
                        version,
                        Optional.ofNullable(ftn3rev),
                        Optional.ofNullable(types),
                        Optional.ofNullable(funcs),
                        Optional.ofNullable(desc),
                        Optional.ofNullable(inherit),
                        Optional.ofNullable(imports),
                        Optional.ofNullable(requires));

        return hydrate(spec, outErrors);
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
                        ver, Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)));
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
                var parsed_size = Integer.parseInt(m.group(1));
                switch (m.group(2)) {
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
            case START_OBJECT:
                {
                    var keys = new ArrayList<String>();
                    var values = new ArrayList<TransitSpec.Value>();
                    for (var key = parser.nextName(); key != null; key = parser.nextName()) {
                        token = parser.nextToken();
                        keys.add(key);
                        values.add(parseValue());
                    }
                    return new ValueRI.MapValue(
                            keys.toArray(new String[0]), values.toArray(new TransitSpec.Value[0]));
                }
            case START_ARRAY:
                {
                    var values = new ArrayList<TransitSpec.Value>();
                    for (token = parser.nextToken();
                            token != JsonToken.END_ARRAY;
                            token = parser.nextToken()) {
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
     * Parse type reference
     * @param prop property name
     * @return parsed type
     */
    private IfaceSpecRI.Type parseTypeVariation(String prop) {
        if (token == JsonToken.VALUE_STRING) {
            return new IfaceSpecRI.Type(parser.getString());
        } else if (token == JsonToken.START_ARRAY) {
            var variation = new ArrayList<IfaceSpec.Type>();
            for (token = parser.nextToken();
                    token != JsonToken.END_ARRAY;
                    token = parser.nextToken()) {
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

            return new IfaceSpecRI.Type(variation);
        }

        parser.skipChildren();
        return null;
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

            IfaceSpec.Type type = null;
            Number min = null;
            Number max = null;
            Integer minlen = null;
            Integer maxlen = null;
            String regex = null;
            IfaceSpec.Type elemtype = null;
            Map<String, IfaceSpec.Type.Field> fields = null;
            List<TransitSpec.Value> items = null;
            String desc = null;
            List<IfaceSpec.Type> variation = null;

            if (token == JsonToken.START_OBJECT) {
                for (var typeProp = parser.nextName();
                        typeProp != null;
                        typeProp = parser.nextName()) {
                    token = parser.nextToken();

                    switch (typeProp) {
                        case "type":
                            {
                                // Type invariant is forbidden as extended attributes assume a
                                // specific base type.
                                var typeStr = parseStringProp(typeProp);
                                if (typeStr != null) {
                                    type = new IfaceSpecRI.Type(parser.getString());
                                }
                            }
                            break;
                        case "min":
                            min = parseNumber(typeProp);
                            break;
                        case "max":
                            max = parseNumber(typeProp);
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
                        case "elemtype":
                            elemtype = parseTypeVariation(typeProp);
                            break;
                        case "fields":
                            assertToken(
                                    JsonToken.START_OBJECT, "prop ''{0}'' is not object", typeProp);
                            fields = new LinkedHashMap<>();

                            for (var fieldName = parser.nextName();
                                    fieldName != null;
                                    fieldName = parser.nextName()) {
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
                                                addError(
                                                        "unknown FTN3 type field property: ''{0}''",
                                                        paramProp);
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
                            if (checkToken(
                                    JsonToken.START_ARRAY, "''{0}'' is not array", typeProp)) {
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

                if (type != null) {
                    var variationOpt = type.variation();

                    if (variationOpt.isPresent()) {
                        variation = variationOpt.get();
                        type = null;
                    }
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
                            Optional.ofNullable(minlen),
                            Optional.ofNullable(maxlen),
                            Optional.ofNullable(regex),
                            Optional.ofNullable(elemtype),
                            Optional.ofNullable(fields),
                            Optional.ofNullable(items),
                            Optional.ofNullable(desc),
                            Optional.ofNullable(variation)));
        }

        if (types.isEmpty()) {
            addError("''types'' is empty");
            return null;
        }

        return types;
    }

    /**
     * Parse "funcs" section.
     * @return parsed funcs
     */
    private Map<String, IfaceSpec.Func> parseFuncs() {
        var funcs = new LinkedHashMap<String, IfaceSpec.Func>();

        for (var funcName = parser.nextName(); funcName != null; funcName = parser.nextName()) {
            token = parser.nextToken();

            pushContext(MessageFormat.format("funcs[{0}]", funcName));

            if (!funcRe.matcher(funcName).matches()) {
                addError("invalid func name: ''{0}''", funcName);
            }

            assertToken(JsonToken.START_OBJECT, "func definition is not object");

            Map<String, IfaceSpec.Func.Param> params = null;
            Map<String, IfaceSpec.Func.Result> results = null;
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
                    case "params":
                        assertToken(JsonToken.START_OBJECT, "prop ''{0}'' is not object", funcProp);
                        params = new LinkedHashMap<>();

                        for (var paramName = parser.nextName();
                                paramName != null;
                                paramName = parser.nextName()) {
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
                                            addError(
                                                    "unknown FTN3 func param property: ''{0}''",
                                                    paramProp);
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
                    case "results":
                        if (token == JsonToken.VALUE_STRING) {
                            result =
                                    new IfaceSpecRI.Func.Result(
                                            0,
                                            new IfaceSpecRI.Type(parser.getString()),
                                            Optional.empty());
                        } else if (token == JsonToken.START_OBJECT) {
                            results = new LinkedHashMap<>();
                            for (var resName = parser.nextName();
                                    resName != null;
                                    resName = parser.nextName()) {
                                token = parser.nextToken();

                                pushContext(MessageFormat.format("results[{0}]", resName));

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
                                            case "type":
                                                resType = parseTypeVariation(resProp);
                                                break;
                                            case "desc":
                                                resDesc = parseStringProp(resProp);
                                                break;
                                            default:
                                                addError(
                                                        "unknown FTN3 func result property: ''{0}''",
                                                        resProp);
                                                parser.skipChildren();
                                        }
                                    }
                                } else {
                                    resType = parseTypeVariation("type shortcut");
                                }

                                if (resType != null) {
                                    results.put(
                                            resName,
                                            new IfaceSpecRI.Func.Result(
                                                    results.size(),
                                                    resType,
                                                    Optional.ofNullable(resDesc)));
                                } else {
                                    addError("result type is undefined");
                                }
                                popContext();
                            }
                        } else {
                            addError("prop ''{0}'' has invalid format", funcProp);
                        }

                        if (results != null && results.isEmpty()) {
                            addError("prop ''{0}'' is empty", funcProp);
                            results = null;
                        }
                        break;
                    case "throws":
                        assertToken(JsonToken.START_ARRAY, "prop ''{0}'' is not array", funcProp);
                        throwsList = new LinkedHashSet<>();

                        for (token = parser.nextToken();
                                token != JsonToken.END_ARRAY;
                                token = parser.nextToken()) {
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

            funcs.put(
                    funcName,
                    new IfaceSpecRI.Func(
                            null,
                            funcName,
                            funcs.size(),
                            Optional.ofNullable(params),
                            Optional.ofNullable(results),
                            Optional.ofNullable(result),
                            rawupload,
                            rawresult,
                            Optional.ofNullable(throwsList),
                            heavy,
                            Optional.ofNullable(maxreqsize),
                            Optional.ofNullable(maxrspsize),
                            Optional.ofNullable(seclvl),
                            Optional.ofNullable(desc)));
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
        // Make existing errors do not affect dependency loading
        var outLoaderErrors = new ArrayList<ValidationError>();
        var res = loader.loadIface(ifacever, outLoaderErrors);
        outErrors.addAll(outLoaderErrors);
        return res;
    }

    /**
     * Add error to the output.
     * @param err message, including formatters
     * @param args optional formatting arguments
     */
    private void addError(String err, Object... args) {
        err = MessageFormat.format(err, args);
        lastError = new ValidationError(String.join(":", context), err);
        outErrors.add(lastError);
    }

    /**
     * Push error context.
     * @param part context short description
     */
    private void pushContext(String part) {
        context.add(part);
    }

    /**
     * Pop error context.
     */
    private void popContext() {
        context.remove(context.size() - 1);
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
            throw lastError;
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
            return new IfaceSpecRI.Type(variation);
        }

        // Unreachable code
        throw new IllegalStateException("Unreachable in type reference");
    }

    /**
     * Hydration and freezing of parse-time types
     * @param spec parsed spec
     * @param types parse-time types structure
     */
    private void hydrateTypes(IfaceSpec spec, Map<String, IfaceSpec.Type> types) {
        types.forEach(
                (typeName, typeDef) -> {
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
                        fieldsMap.forEach(
                                (fieldName, fieldDef) -> {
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

                    popContext();

                    // In-place replacement
                    types.put(
                            typeName,
                            new IfaceSpecRI.Type(
                                    spec.ifacever(),
                                    typeName,
                                    typeDef.itemOrder(),
                                    baseType,
                                    typeDef.min(),
                                    typeDef.max(),
                                    typeDef.minlen(),
                                    typeDef.maxlen(),
                                    typeDef.regex(),
                                    elemtype,
                                    fields,
                                    items,
                                    typeDef.desc(),
                                    variation));
                });
    }

    /**
     * Hydration and freezing of parse-time funcs
     * @param spec parsed spec
     * @param funcs parse-time funcs structure
     */
    private void hydrateFuncs(IfaceSpec spec, Map<String, IfaceSpec.Func> funcs) {
        funcs.forEach(
                (funcName, funcDef) -> {
                    pushContext(MessageFormat.format("funcs[{0}]", funcName));

                    var params = funcDef.params();
                    var results = funcDef.results();
                    var result = funcDef.result();
                    var throwsList = funcDef.throwsList();

                    if (params.isPresent()) {
                        var paramsMap = params.get();
                        paramsMap.forEach(
                                (paramName, paramDef) -> {
                                    paramsMap.put(
                                            paramName,
                                            new IfaceSpecRI.Func.Param(
                                                    paramDef.itemOrder(),
                                                    hydrateTypeRef(spec, paramDef.type()),
                                                    paramDef.defaultValue(),
                                                    paramDef.desc()));
                                });
                        params = Optional.of(Collections.unmodifiableMap(paramsMap));
                    }

                    if (results.isPresent()) {
                        var resultsMap = results.get();
                        resultsMap.forEach(
                                (resName, resDef) -> {
                                    resultsMap.put(
                                            resName,
                                            new IfaceSpecRI.Func.Result(
                                                    resDef.itemOrder(),
                                                    hydrateTypeRef(spec, resDef.type()),
                                                    resDef.desc()));
                                });
                        results = Optional.of(Collections.unmodifiableMap(resultsMap));
                    }

                    if (result.isPresent()) {
                        var resDef = result.get();
                        result =
                                Optional.of(
                                        new IfaceSpecRI.Func.Result(
                                                resDef.itemOrder(),
                                                hydrateTypeRef(spec, resDef.type()),
                                                resDef.desc()));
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
                                    results,
                                    result,
                                    funcDef.rawupload(),
                                    funcDef.rawresult(),
                                    throwsList,
                                    funcDef.heavy(),
                                    funcDef.maxreqsize(),
                                    funcDef.maxrspsize(),
                                    funcDef.seclvl(),
                                    funcDef.desc()));
                });
    }

    /**
     * Replace temporary type objects with proper references and freeze mutable
     * types.
     *
     * @param spec Parsed spec object.
     * @param outErrors output errors.
     * @return new frozen spec or null on errors.
     */
    private IfaceSpec hydrate(final IfaceSpecRI spec, List<ValidationError> outErrors) {
        spec.types().ifPresent((types) -> hydrateTypes(spec, types));
        spec.funcs().ifPresent((funcs) -> hydrateFuncs(spec, funcs));

        // ---
        if (!outErrors.isEmpty()) {
            return null;
        }

        // ---
        var frozen =
                new Object() {
                    Map<String, IfaceSpec.Type> types = null;
                    Map<String, IfaceSpec.Func> funcs = null;
                    List<IfaceSpec> imports = null;
                    Set<String> requires = null;
                };

        spec.types().ifPresent(v -> frozen.types = Collections.unmodifiableMap(v));
        spec.funcs().ifPresent(v -> frozen.funcs = Collections.unmodifiableMap(v));
        spec.imports().ifPresent(v -> frozen.imports = Collections.unmodifiableList(v));
        spec.requires().ifPresent(v -> frozen.requires = Collections.unmodifiableSet(v));

        var frozenSpec =
                new IfaceSpecRI(
                        spec.ifacever(),
                        spec.iface(),
                        spec.version(),
                        spec.ftn3rev(),
                        Optional.ofNullable(frozen.types),
                        Optional.ofNullable(frozen.funcs),
                        spec.desc(),
                        spec.inherit(),
                        Optional.ofNullable(frozen.imports),
                        Optional.ofNullable(frozen.requires));

        if (!validate(frozenSpec, outErrors)) {
            return null;
        }

        return frozenSpec;
    }

    /**
     * {@inheritDoc}
     */
    public boolean validate(IfaceSpec spec, List<ValidationError> outErrors) {
        pushContext("spec");
        var ftn3rev = spec.ftn3rev().orElse(new IfaceSpecRI.Version("1.0", 1, 0));
        final int ftn3major = ftn3rev.major();
        final int ftn3minor = ftn3rev.minor();

        if (ftn3major != 1 || ftn3minor > 9) {
            addError("unsupported ftn3rev: ''{0}''", ftn3rev.text());
            popContext();
            return false;
        }

        // ---
        var type_names = new HashSet<String>();
        var state =
                new Object() {
                    boolean have_maxreqrspsize = false;
                    boolean have_result_type = false;
                    boolean have_type_variations = false;
                    boolean have_string_minmaxlen = false;
                    boolean have_map_elemtype = false;
                    boolean have_seclvl = false;
                    boolean have_heavy = false;
                };
        Consumer<String> inspect_type_name = (typeName) -> {
            type_names.add(typeName);

            switch (typeName) {
                case IfaceSpec.TYPE_data:
                case IfaceSpec.TYPE_set:
                case IfaceSpec.TYPE_enum:
                case IfaceSpec.TYPE_map:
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
        spec.inherit()
                .ifPresent(
                        inh -> {
                            inh.ftn3rev()
                                    .ifPresent(
                                            rev -> {
                                                if (ftn3major != rev.major()
                                                        || ftn3minor < rev.minor()) {
                                                    addError(
                                                            "cannot inherit spec of incompatible ftn3rev: ''{0}''",
                                                            inh.ifacever());
                                                }
                                            });

                            // Assume all dependencies are pre-validated
                            // validate(inh, outErrors);
                        });
        spec.imports()
                .ifPresent(
                        imports -> {
                            imports.forEach(
                                    imp -> {
                                        imp.ftn3rev()
                                                .ifPresent(
                                                        rev -> {
                                                            if (ftn3major != rev.major()
                                                                    || ftn3minor < rev.minor()) {
                                                                addError(
                                                                        "cannot import spec of incompatible ftn3rev: ''{0}''",
                                                                        imp.ifacever());
                                                            }
                                                        });

                                        // Assume all dependencies are pre-validated
                                        // validate(imp, outErrors);
                                    });
                        });
        spec.types().ifPresent(types -> {
            types.forEach((typeName, typeDef) -> {
                pushContext(MessageFormat.format("types[{0}]", typeName));
                typeDef.type().ifPresent(bt -> {
                    type_names.add(bt.itemName());
                });
                typeDef.variation().ifPresent(v -> {
                    state.have_type_variations = true;
                    v.forEach(bt -> {
                        inspect_type_name.accept(bt.itemName());
                    });
                });
                typeDef.fields().ifPresent( fields -> {
                    fields.forEach((m, f) -> {
                        inspect_type.accept(f.type());
                    });
                });
                typeDef.elemtype().ifPresent( elemtype -> {
                    inspect_type.accept(elemtype);
                });

                String base_type = null;
                for (var t = typeDef.type(); t.isPresent(); t = t.get().type()) {
                    // Variation is not supported for type inheritance
                    base_type = t.get().itemName();
                }
                if (base_type == null) {
                    base_type = new String();
                }

                if (typeDef.min().isPresent() || typeDef.max().isPresent()) {
                    switch (base_type) {
                    case IfaceSpec.TYPE_integer:
                    case IfaceSpec.TYPE_number:
                        break;
                    default:
                        addError("''min''/''max'' is supported only for ''number'' and ''integer''");
                    }
                }

                if (typeDef.minlen().isPresent() || typeDef.maxlen().isPresent()) {
                    switch (base_type) {
                    case IfaceSpec.TYPE_array:
                    case IfaceSpec.TYPE_data:
                        break;
                    case IfaceSpec.TYPE_string:
                        state.have_string_minmaxlen = true;
                        break;
                    default:
                        addError("''minlen''/''maxlen'' is supported only for ''string'', ''array'' and ''data''");
                    }
                }

                if (typeDef.regex().isPresent() && !IfaceSpec.TYPE_string.equals(base_type)) {
                    addError("''regex'' is supported only for ''string''");
                }

                if (typeDef.fields().isPresent() && !IfaceSpec.TYPE_map.equals(base_type)) {
                    addError("''fields'' is supported only for ''map''");
                }

                if (typeDef.elemtype().isPresent()) {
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

                if (typeDef.items().isPresent()) {
                    switch (base_type) {
                    case IfaceSpec.TYPE_enum:
                    case IfaceSpec.TYPE_set:
                        break;
                    default:
                        addError("''items'' is supported only for ''enum'' and ''set''");
                    }
                }

                switch (base_type) {
                    case IfaceSpec.TYPE_enum:
                    case IfaceSpec.TYPE_set:
                        if (!typeDef.items().isPresent()) {
                            addError("''enum'' and ''set'' require ''items''");
                        }
                        break;
                    case IfaceSpec.TYPE_map:
                        if (!typeDef.fields().isPresent() && !typeDef.elemtype().isPresent()) {
                            addError("''map'' requires ''fields'' or ''elemtype''");
                        }
                        break;
                    default:
                }

                popContext();
            });
        });
        spec.funcs()
                .ifPresent(
                        funcs -> {
                            funcs.forEach(
                                    (funcName, funcDef) -> {
                                        if (funcDef.maxreqsize().isPresent()
                                                || funcDef.maxrspsize().isPresent()) {
                                            state.have_maxreqrspsize = true;
                                        }
                                        funcDef.params()
                                                .ifPresent(
                                                        params -> {
                                                            params.forEach(
                                                                    (paramName, paramDef) -> {
                                                                        inspect_type.accept(paramDef.type());
                                                                    });
                                                        });
                                        funcDef.results()
                                                .ifPresent(
                                                        results -> {
                                                            results.forEach(
                                                                    (resName, resDef) -> {
                                                                        inspect_type.accept(resDef.type());
                                                                    });
                                                        });
                                        funcDef.result()
                                                .ifPresent(
                                                        r -> {
                                                            state.have_result_type = true;

                                                            inspect_type.accept(r.type());
                                                        });
                                        if (funcDef.seclvl().isPresent()) {
                                            state.have_seclvl = true;
                                        }
                                        if (funcDef.heavy()) {
                                            state.have_heavy = true;
                                        }
                                    });
                        });

        // ---
        if (type_names.contains(IfaceSpec.TYPE_data)
            && (!spec.requires().isPresent() || !spec.requires().get().contains(IfaceSpec.REQUIRE_BinaryData))) {
            addError("''data'' binary type requires ''BinaryData'' constraint");
        }

        // ---
        if (ftn3minor < 10) {
            // type variations support in detailed "fields", "elemtype", "params", and "results"
            // definitions.
            // NOTE: skip validation, it is not reflected in object tree properly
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
                addError("''minlen''/''maxlen'' for string type requires FTN3 rev 1.5 or above");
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

        popContext();
        return outErrors.isEmpty();
    }

    /**
     * {@inheritDoc}
     */
    public boolean checkBackwardCompat(IfaceSpec spec, List<ValidationError> outErrors) {
        return false;
    }
}
