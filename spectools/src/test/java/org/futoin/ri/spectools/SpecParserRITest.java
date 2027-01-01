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

import java.util.ArrayList;
import java.util.Optional;
import org.futoin.api.spec.IfaceSpec;
import org.futoin.api.spec.SpecParser;
import org.futoin.api.spec.ValidationError;
import org.junit.jupiter.api.Test;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.util.JsonRecyclerPools;

class SpecParserRITest {
    final JsonFactory jsonFactory = JsonFactory.builder()
            .recyclerPool(JsonRecyclerPools.nonRecyclingPool())
            .build();
    final SpecParser parser = new SpecParserRI(jsonFactory, (ifacever, loaderErrors) -> mockIfaceSpec(ifacever));

    Optional<IfaceSpec> mockIfaceSpec(String ifacever) {
        var parts = ifacever.split(":");
        var iface = parts[0];
        var version = parts[1];
        if (iface.equals("missing")) {
            return Optional.empty();
        }
        var verParts = version.split("\\.");
        var major = Integer.parseInt(verParts[0]);
        var minor = Integer.parseInt(verParts[1]);
        return Optional.of(new IfaceSpecRI(
                ifacever,
                iface,
                new IfaceSpecRI.Version(version, major, minor),
                Optional.ofNullable(version.equals("1.0") ? null : new IfaceSpecRI.Version(version, major, minor)),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty()));
    }

    @Test
    void complexTest() {
        var outErrors = new ArrayList<String>();
        var origSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "inherit": "com.example.base:1.8",
            "imports": [
                "com.example.import1:1.0",
                "com.example.import2:1.9"
            ],
            "types": {
                "CustomAlias" : "integer",
                "CustomVariant" : ["integer", "boolean"],
                "CustomInteger": {
                    "type": "integer",
                    "min": 1,
                    "max": 1000000000000,
                    "class": "int64"
                },
                "CustomUint64": {
                    "type": "integer",
                    "class": "uint64"
                },
                "CustomDouble": {
                    "type": "number",
                    "min": 1.23,
                    "max": 1000000000000.23
                },
                "CustomString": {
                    "type": "string",
                    "minlen": 1,
                    "maxlen": 999,
                    "regex": "abc.*"
                },
                "CustomArray": {
                    "type": "array",
                    "minlen": 1,
                    "maxlen": 20,
                    "elemtype": "CustomAlias"
                },
                "CustomMapElements": {
                    "type": "map",
                    "keytype": "CustomString",
                    "elemtype": ["CustomInteger", "CustomString"]
                },
                "CustomMapFields": {
                    "type": "map",
                    "fields": {
                        "alias_field": "CustomAlias",
                        "variant_field": ["CustomInteger", "CustomString"],
                        "details_field": {
                            "type": "CustomAlias",
                            "optional": true,
                            "desc": "Field Desc"
                        },
                        "details_variant": {
                            "type": ["CustomInteger", "CustomString"],
                            "desc": "Field Desc"
                        }
                    },
                    "desc": "Type Desc"
                },
                "CustomData": {
                    "type": "data",
                    "minlen": 1,
                    "maxlen": 20
                },
                "CustomEnum": {
                    "type": "enum",
                    "items": [123, "Some Value"]
                },
                "CustomEnumInt": {
                    "type": "enum",
                    "items": [123, "234"],
                    "class": "uint32"
                },
                "CustomSet": {
                    "type": "set",
                    "items": [123, "Some Value", 345]
                },
                "CustomBitSet": {
                    "type": "set",
                    "items": [123, "234", 345],
                    "class": "bitset"
                },
                "CustomSetIntArray": {
                    "type": "set",
                    "items": [123, "234", 345],
                    "class": "uint8"
                },
                "CustomDecimal": {
                    "type": "decimal",
                    "class": "25.3",
                    "min": "1.0",
                    "max": "30.0"
                },
                "KeyTypeEnum" : {
                    "type": "enum",
                    "items": [123, "Item"]
                },
                "KeyTypeStr" : {
                    "type": "string",
                    "regex": "^abc"
                },
                "MapKeyType" : {
                    "type": "map",
                    "keytype": ["KeyTypeEnum", "KeyTypeStr"]
                },
                "CustomDate": {
                    "type": "datetime",
                    "class": "date"
                }
            },
            "events": {
                "oneWay": {
                    "params": {
                        "default_int": {
                            "type": "integer",
                            "default": "123"
                        },
                        "default_long": {
                            "type": "CustomInteger",
                            "default": "123000000000"
                        },
                        "default_uint64": {
                            "type": "CustomUint64",
                            "default": "123000000000"
                        },
                        "default_float": {
                            "type": "number",
                            "default": "1.23"
                        },
                        "default_double": {
                            "type": "number",
                            "default": "1000000000.23"
                        },
                        "default_decimal": {
                            "type": "CustomDecimal",
                            "default": "12345678901234567890123.45"
                        },
                        "default_date": {
                            "type": "CustomDate",
                            "default": "1901-01-01"
                        },
                        "default_enum": {
                            "type": "CustomEnum",
                            "default": "Some Value"
                        }
                    },
                    "maxreqsize": "512B",
                    "seclvl": "SomeLevel",
                    "desc": "Func Desc"
                }
            },
            "funcs": {
                "customFunc": {
                    "params": {
                        "prm_alias": "CustomAlias",
                        "prm_detail": {
                            "type": "CustomString",
                            "desc": "Param Desc"
                        },
                        "prm_variant": ["CustomInteger", "CustomString"],
                        "prms_detail_variant": {
                            "type": ["CustomInteger", "CustomString"]
                        },
                        "default_null": {
                            "type": ["CustomInteger", "CustomString"],
                            "default": null
                        },
                        "default_false": {
                            "type": "boolean",
                            "default": false
                        },
                        "default_true": {
                            "type": "boolean",
                            "default": true
                        },
                        "default_string": {
                            "type": "string",
                            "default": "str"
                        },
                        "default_int": {
                            "type": "integer",
                            "default": 123
                        },
                        "default_long": {
                            "type": "CustomInteger",
                            "default": 123000000000
                        },
                        "default_float": {
                            "type": "number",
                            "default": 1.23
                        },
                        "default_double": {
                            "type": "number",
                            "default": 1000000000.23
                        },
                        "default_map": {
                            "type": "any",
                            "default": {
                                "some_key": {
                                    "nested": true
                                }
                            }
                        },
                        "default_array": {
                            "type": "any",
                            "default": [ 123, "Some Value", { "some_key": true }]
                        },
                        "default_decimal": {
                            "type": "CustomDecimal",
                            "default": "12345678901234567890123.45"
                        }
                    },
                    "result": {
                        "res_alias": "CustomAlias",
                        "res_detail": {
                            "type": "CustomString",
                            "desc": "Result Desc"
                        },
                        "res_variant": ["CustomInteger", "CustomString"],
                        "res_detail_variant": {
                            "type": ["CustomInteger", "CustomString"]
                        }
                    },
                    "throws": ["SomeError", "SomeOtherError"],
                    "maxreqsize": "512B",
                    "maxrspsize": "128K",
                    "seclvl": "SomeLevel",
                    "desc": "Func Desc"
                },
                "resultAlias": {
                    "result": "CustomString",
                    "rawupload": true
                },
                "rawResultFunc": {
                    "heavy": true,
                    "rawresult": true,
                    "maxrspsize": "2M"
                }
            },
            "desc": "Test Desc",
            "requires": [
                "SecureChannel",
                "BinaryData"
            ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        outErrors.forEach(ve -> System.err.println(ve));
        assertTrue(outErrors.isEmpty());
        assertNotNull(origSpec);

        // ---
        outErrors.clear();
        var compiledSpec =
                parser.dump(origSpec, (errs) -> outErrors.addAll(errs)).orElse(null);
        outErrors.forEach(ve -> System.err.println(ve));
        assertNotNull(compiledSpec);

        outErrors.clear();
        var ifaceSpec =
                parser.parse(compiledSpec, (errs) -> outErrors.addAll(errs)).orElse(null);

        // ---
        outErrors.forEach(ve -> System.err.println(ve));

        assertTrue(outErrors.isEmpty());
        assertNotNull(ifaceSpec);

        assertEquals("com.example.test:1.23", ifaceSpec.ifacever());
        assertEquals(1, ifaceSpec.version().major());
        assertEquals(23, ifaceSpec.version().minor());
        assertThat(ifaceSpec.ftn3rev())
                .hasValueSatisfying(v -> assertThat(v.text()).isEqualTo("1.10"));
        assertThat(ifaceSpec.types()).hasValueSatisfying(map -> {
            assertThat(map).hasSize(20);
            assertThat(map.get("CustomInteger").min().get()).isEqualTo(1);
            assertThat(map.get("CustomInteger").max().get()).isEqualTo(1000000000000L);
            assertThat(map.get("CustomDouble").min().get()).isEqualTo(1.23);
            assertThat(map.get("CustomDouble").max().get()).isEqualTo(1000000000000.23);
            assertThat(map.get("CustomString").regex().get()).isEqualTo("abc.*");
            assertThat(map.get("CustomArray").type().get().itemName()).isEqualTo("array");
            assertThat(map.get("CustomArray").minlen().get()).isEqualTo(1);
            assertThat(map.get("CustomArray").maxlen().get()).isEqualTo(20);
            assertThat(map.get("CustomArray").elemtype().get()).isSameAs(map.get("CustomAlias"));
            assertThat(map.get("CustomMapFields")
                            .fields()
                            .get()
                            .get("details_field")
                            .optional())
                    .isTrue();
            assertThat(map.get("CustomEnum").items().get().get(1)).isInstanceOf(ValueRI.StringValue.class);
            assertThat(map.get("CustomDecimal").storageClass().get().types().contains("decimal"))
                    .isTrue();
            assertThat(map.get("CustomDecimal").storageClass().get().precision().get())
                    .isEqualTo(25);
            assertThat(map.get("CustomDecimal").storageClass().get().scale().get())
                    .isEqualTo(3);
        });
        assertThat(ifaceSpec.funcs()).hasValueSatisfying(map -> {
            assertThat(map).hasSize(4);
            var params = map.get("customFunc").params().get();
            assertThat(params.get("prm_alias").type().itemName()).isEqualTo("CustomAlias");
            assertThat(params.get("prm_detail").type().itemName()).isEqualTo("CustomString");
            assertThat(params.get("prm_detail").desc().get()).isEqualTo("Param Desc");
            assertThat(params.get("prm_variant").type().itemName()).isNull();
            assertThat(params.get("default_null").defaultValue().get()).isInstanceOf(ValueRI.NullValue.class);
            assertThat(params.get("default_null")
                            .type()
                            .variation()
                            .get()
                            .get(0)
                            .itemName())
                    .isEqualTo("CustomInteger");
            assertThat(params.get("default_null")
                            .type()
                            .variation()
                            .get()
                            .get(1)
                            .itemName())
                    .isEqualTo("CustomString");
            assertThat(params.get("default_false").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.BoolValue.class);
                assertThat(v.asBool()).isFalse();
            });
            assertThat(params.get("default_true").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.BoolValue.class);
                assertThat(v.asBool()).isTrue();
            });
            assertThat(params.get("default_string").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.StringValue.class);
                assertThat(v.asString()).isEqualTo("str");
            });
            assertThat(params.get("default_int").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.IntValue.class);
                assertThat(v.asInt()).isEqualTo(123);
                assertThat(v.asLong()).isEqualTo(123L);
            });
            assertThat(params.get("default_long").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.LongValue.class);
                assertThat(v.asLong()).isEqualTo(123000000000L);
            });
            assertThat(params.get("default_float").defaultValue()).hasValueSatisfying(v -> {
                // Known Jackson issue
                // assertThat(v).isInstanceOf(ValueRI.FloatValue.class);
                assertThat(v.asDouble()).isEqualTo(1.23);
            });
            assertThat(params.get("default_double").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.DoubleValue.class);
                assertThat(v.asDouble()).isEqualTo(1000000000.23);
            });
            assertThat(params.get("default_map").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.MapValue.class);
                assertThat(v.getItem("some_key").getItem("nested").asBool()).isTrue();
            });
            assertThat(params.get("default_array").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.SequenceValue.class);
                assertThat(v.getItem(2).getItem("some_key").asBool()).isTrue();
            });
            assertThat(params.get("default_decimal").defaultValue()).hasValueSatisfying(v -> {
                assertThat(v).isInstanceOf(ValueRI.DecimalValue.class);
                assertThat(v.asString()).isEqualTo("12345678901234567890123.45");
            });
            assertThat(map.get("customFunc").maxreqsize().get()).isEqualTo(512);
            assertThat(map.get("customFunc").maxrspsize().get()).isEqualTo(128 * 1024);
            assertThat(map.get("customFunc").seclvl().get()).isEqualTo("SomeLevel");
            assertThat(map.get("customFunc").desc().get()).isEqualTo("Func Desc");
            assertThat(map.get("rawResultFunc").maxrspsize().get()).isEqualTo(2 * 1024 * 1024);
            assertThat(map.get("rawResultFunc").rawupload()).isFalse();
            assertThat(map.get("rawResultFunc").rawresult()).isTrue();
            assertThat(map.get("rawResultFunc").heavy()).isTrue();
        });
        assertThat(ifaceSpec.inherit())
                .hasValueSatisfying(spec -> assertThat(spec.iface()).isEqualTo("com.example.base"));
        assertThat(ifaceSpec.imports())
                .hasValueSatisfying(list -> assertThat(list).hasSize(2));
        assertThat(ifaceSpec.desc()).hasValueSatisfying(str -> assertThat(str).isEqualTo("Test Desc"));
        assertThat(ifaceSpec.requires())
                .hasValueSatisfying(map -> assertThat(map).hasSize(2).contains("SecureChannel", "BinaryData"));

        // Test frozen
        // ---
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.types().get().put("fail", null);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.funcs().get().put("fail", null);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.imports().get().add(ifaceSpec);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.requires().get().add("fail");
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            var type = ifaceSpec.types().get().get("CustomVariant");
            type.variation().get().add(type);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            var type = ifaceSpec.types().get().get("CustomMapElements");
            type.elemtype().get().variation().get().add(type);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            var type = ifaceSpec.types().get().get("CustomMapFields");
            type.fields().get().get("variant_field").type().variation().get().add(type);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            var type = ifaceSpec.types().get().get("CustomEnum");
            type.items().get().add(new ValueRI.IntValue(123));
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.funcs().get().get("customFunc").params().get().put("fail", null);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.funcs().get().get("customFunc").resultVars().get().put("fail", null);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec
                    .funcs()
                    .get()
                    .get("customFunc")
                    .resultVars()
                    .get()
                    .get("res_variant")
                    .type()
                    .variation()
                    .get()
                    .add(null);
        });
        assertThrows(UnsupportedOperationException.class, () -> {
            ifaceSpec.funcs().get().get("customFunc").throwsList().get().add("fail");
        });
    }

    @Test
    void invalidIfaceIdentifier() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.Test",
            "version": "1.23"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: invalid iface name: 'com.example.Test'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidIfaceTypes() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": [ "com.example.Test" ],
            "version": [ "1.23" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'iface' is not string", outErrors.get(0));
        assertEquals("spec: prop 'version' is not string", outErrors.get(1));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidVersion() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23.1"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: invalid iface 'version': '1.23.1'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidFtn3Rev() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: invalid iface 'ftn3rev': '1'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidTypes() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "types": []
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'types' is not object", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidFuncs() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": []
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'funcs' is not object", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidInherit() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "inherit": []
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'inherit' is not string", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void unknownInherit() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "inherit": "missing:1.0"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: Failed to load spec parent:'missing:1.0'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidImports() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "imports": "missing:1.0"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'imports' is not array", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidImportsNested() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "imports": [123]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'imports' item is not string", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void missingImports() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "imports": [ "missing:1.0" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: Failed to load spec import:'missing:1.0'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidRequires() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "requires": "Invalid"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'requires' is not array", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void invalidRequiresNested() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "requires": [ 123 ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'requires' item is not string", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void duplicateRequires() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "requires": [ "SecureChannel", "SecureChannel" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: duplicate 'requires' item: 'SecureChannel'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void duplicateEventFunc() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "events": {
                "e1": {}
            },
            "funcs": {
                "e1": {}
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: function or event 'e1' already exists", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void unsupportedSignature() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "sig": "unsupported"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertThat(outErrors.stream().toArray())
                .usingRecursiveComparison()
                .isEqualTo(new String[] {"spec: Unsupported spec signature type"});
        assertNull(ifaceSpec);
    }

    @Test
    void invalidSignature() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "sig": "FTNSIG:S256:hash"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertThat(outErrors.stream().toArray())
                .usingRecursiveComparison()
                .isEqualTo(new String[] {"spec: Spec hash mismatches computed hash"});
        assertNull(ifaceSpec);
    }

    @Test
    void unknownKey() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "wrong_key": [ "SecureChannel", "SecureChannel" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: unknown FTN3 spec section: 'wrong_key'", outErrors.get(0));
        assertNull(ifaceSpec);
    }

    @Test
    void emptyTypesFuncs() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": {},
            "types": {}
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray())
                .isEqualTo(new String[] {"spec: 'funcs' is empty", "spec: 'types' is empty"});
        assertNull(ifaceSpec);
    }

    @Test
    void wrongAttributeTypes() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": {
                "f1": {
                    "maxreqsize": 123
                },
                "f2": {
                    "maxrspsize": "123",
                    "heavy": false,
                    "unknown_key": true
                }
            },
            "types": {
                "T1": {
                    "type": "number",
                    "min": "123"
                },
                "T1max": {
                    "type": "number",
                    "max": "123"
                },
                "T1maxtrue": {
                    "type": "number",
                    "max": true
                },
                "T1maxstr": {
                    "type": "number",
                    "max": "invalid decimal"
                },
                "T2": {
                    "type": "string",
                    "minlen": "123"
                },
                "T3min": {
                    "type": "number",
                    "min": "123",
                    "class": "uint32"
                },
                "T3max": {
                    "type": "number",
                    "max": "123",
                    "class": "uint32"
                },
                "T4min": {
                    "type": "number",
                    "min": "123",
                    "class": "uint64"
                },
                "T4max": {
                    "type": "number",
                    "max": "123",
                    "class": "uint64"
                },
                "T5": {
                    "type": "number",
                    "class": 123
                },
                "T5": {
                    "type": "number",
                    "class": "unsupported"
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:funcs[f1]: prop 'maxreqsize' is not string",
            "spec:funcs[f2]: prop 'maxrspsize' has invalid format",
            "spec:funcs[f2]: prop 'heavy' can be set only to 'true'",
            "spec:funcs[f2]: Unknown FTN3 func property: 'unknown_key'",
            "spec:types[T1maxtrue]: unsupported value for 'max'",
            "spec:types[T2]: unsupported value for 'minlen'",
            "spec:types[T5]: prop 'class' is not string",
            "spec:types[T5]: unsupported value 'unsupported' in 'class'",
        });
        assertNull(ifaceSpec);
    }

    @Test
    void wrongTypesCases() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "types": {
                "t1": 123,
                "T2": [123],
                "T3": ["integer", "integer"],
                "T4": {
                    "type": 123
                },
                "T5": {
                    "type": "map",
                    "fields": {
                        "F1": {},
                        "f2": {
                            "type": "integer",
                            "unknown_key": 123
                        }
                    },
                    "items": [123, {}, []]
                },
                "T6": {
                    "type": "map",
                    "fields": {},
                    "items": []
                },
                "T7": {
                    "type": "set",
                    "items": 123,
                    "unknown_key": 123
                },
                "DupSamples": {
                    "type": "string",
                    "regex": "^[a-z]{1,11}\\\\.[A-Z0-9]{1,11}$",
                    "samples": [
                        "a.A",
                        "a.A"
                    ]
                },
                "EmptySamples": {
                    "type": "string",
                    "regex": "^[a-z]{1,11}\\\\.[A-Z0-9]{1,11}$",
                    "samples": [true]
                },
                "WrongSamples": {
                    "type": "string",
                    "regex": "^[a-z]{1,11}\\\\.[A-Z0-9]{1,11}$",
                    "samples": "SomeSample"
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[t1]: invalid type name: 't1'",
            "spec:types[T2]: prop 'type variation in type alias' item is not string",
            "spec:types[T2]: type variation is empty",
            "spec:types[T3]: type in variation duplicate: 'integer'",
            "spec:types[T4]: prop 'type' is not string",
            "spec:types[T4]: 'type' attribute is required",
            "spec:types[T5]:fields[F1]: invalid field name: 'F1'",
            "spec:types[T5]:fields[F1]: field type is undefined",
            "spec:types[T5]:fields[f2]: unknown FTN3 type field property: 'unknown_key'",
            "spec:types[T5]: invalid 'items' value",
            "spec:types[T5]: invalid 'items' value",
            "spec:types[T6]: prop 'fields' is empty",
            "spec:types[T6]: 'items' is empty",
            "spec:types[T7]: 'items' is not array",
            "spec:types[T7]: Unknown FTN3 type property: 'unknown_key'",
            "spec:types[DupSamples]: duplicate 'samples' item: 'a.A'",
            "spec:types[EmptySamples]: prop 'samples' item is not string",
            "spec:types[EmptySamples]: 'samples' is empty",
            "spec:types[WrongSamples]: 'samples' is not array",
        });
        assertNull(ifaceSpec);
    }

    @Test
    void wrongFuncsCases() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "events": {
                "EventName123": {},
                "EVENT_NAME_123": {},
                "eventName123": {}
            },
            "funcs": {
                "EVENT_NAME_234": {},
                "F1": {
                    "params": {
                        "P1": {
                            "unknown_key": true
                        }
                    },
                    "result": 123
                },
                "f2": {
                    "result": {
                        "R1": "integer",
                        "r2": {
                            "unknown_key": true
                        },
                        "r3": {
                            "type": "integer"
                        }
                    },
                    "throws": [123]
                },
                "f3": {
                    "result": {},
                    "throws": ["Error", "Error"]
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:events[EventName123]: invalid 'events' name: 'EventName123'",
            "spec:funcs[EVENT_NAME_234]: invalid 'funcs' name: 'EVENT_NAME_234'",
            "spec:funcs[F1]: invalid 'funcs' name: 'F1'",
            "spec:funcs[F1]:params[P1]: invalid param name: 'P1'",
            "spec:funcs[F1]:params[P1]: unknown FTN3 func param property: 'unknown_key'",
            "spec:funcs[F1]:params[P1]: param type is undefined",
            "spec:funcs[F1]: prop 'params' is empty",
            "spec:funcs[F1]: prop 'result' has invalid format",
            "spec:funcs[f2]:result[R1]: invalid result name: 'R1'",
            "spec:funcs[f2]:result[r2]: unknown FTN3 func result property: 'unknown_key'",
            "spec:funcs[f2]:result[r2]: result type is undefined",
            "spec:funcs[f2]: prop 'throws' item is not string",
            "spec:funcs[f2]: prop 'throws' is empty",
            "spec:funcs[f3]: prop 'result' is empty",
            "spec:funcs[f3]: duplicate 'throws' item: 'Error'"
        });
        assertNull(ifaceSpec);
    }

    @Test
    void wrongIntItems() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "types": {
                "WrongIntItems": {
                    "type": "enum",
                    "class": "uint32",
                    "items": ["WrongValue"]
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[WrongIntItems]: 'items' must contain only string, integer or decimal integer-in-string values",
        });
        assertNull(ifaceSpec);
    }

    @Test
    void invalidTypeConstraintsOnVariation() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "types": {
                "TV": [ "number", "map", "string" ],
                "Tmin": {
                    "type": "TV",
                    "min": 123
                },
                "Tmax": {
                    "type": "TV",
                    "max": 123
                },
                "Tminlen": {
                    "type": "TV",
                    "minlen": 123
                },
                "Tmaxlen": {
                    "type": "TV",
                    "maxlen": 123
                },
                "Tfields": {
                    "type": "TV",
                    "fields": { "f": "integer" }
                },
                "Titems": {
                    "type": "TV",
                    "items": [ "SomeItem" ]
                },
                "Tkeytype": {
                    "type": "TV",
                    "keytype": "number"
                },
                "Telemtype": {
                    "type": "TV",
                    "elemtype": "number"
                },
                "Tregex": {
                    "type": "TV",
                    "regex": "^$"
                },
                "Tsamples": {
                    "type": "TV",
                    "samples": ["sample"]
                },
                "Tclass": {
                    "type": "TV",
                    "class": "int16"
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            // "spec:types[TV]: 'map' type can be used only in custom type details",
            "spec:types[Tmin]: type constraints are not allowed on type variation",
            "spec:types[Tmax]: type constraints are not allowed on type variation",
            "spec:types[Tminlen]: type constraints are not allowed on type variation",
            "spec:types[Tmaxlen]: type constraints are not allowed on type variation",
            "spec:types[Tfields]: type constraints are not allowed on type variation",
            "spec:types[Titems]: type constraints are not allowed on type variation",
            "spec:types[Tkeytype]: type constraints are not allowed on type variation",
            "spec:types[Telemtype]: type constraints are not allowed on type variation",
            "spec:types[Tregex]: type constraints are not allowed on type variation",
            "spec:types[Tsamples]: type constraints are not allowed on type variation",
            "spec:types[Tclass]: type constraints are not allowed on type variation",
        });
        assertNull(ifaceSpec);
    }

    @Test
    void stringMinMax() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "types": {
                "StringMin": {
                    "type": "string",
                    "min": "1"
                },
                "StringMax": {
                    "type": "string",
                    "max": "1"
                },
                "IntMin": {
                    "type": "integer",
                    "min": "1"
                },
                "IntMax": {
                    "type": "integer",
                    "max": "1"
                },
                "IntMinMaxWrong": {
                    "type": "integer",
                    "min": "1.0",
                    "max": "1.0"
                },
                "FloatMinMaxWrong": {
                    "type": "number",
                    "min": "str",
                    "max": "str"
                },
                "DecimalMinMaxWrong": {
                    "type": "decimal",
                    "min": "str",
                    "max": "str",
                    "class": "10.2"
                },
                "TestDate": {
                    "type": "datetime",
                    "class": "date",
                    "min": "1901-01-01"
                },
                "TestTime": {
                    "type": "datetime",
                    "class": "time",
                    "min": "06:00:00",
                    "max": "18:00:00"
                },
                "TimestampWrong": {
                    "type": "datetime",
                    "class": "timestamp",
                    "min": "1901-01-01T06:00:00Z",
                    "max": "18:00:00"
                },
                "DurationWrong": {
                    "type": "datetime",
                    "class": "duration",
                    "min": "PT20S",
                    "max": "18:00:00"
                },
                "PeriodWrong": {
                    "type": "datetime",
                    "class": "period",
                    "min": "PT20S",
                    "max": "1901-01-01T06:00:00Z/1901-01-01T18:00:00Z"
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[StringMin]: string 'min' and 'max' constraint require storage 'class'",
            "spec:types[StringMax]: string 'min' and 'max' constraint require storage 'class'",
            "spec:types[IntMinMaxWrong]: unsupported string value for 'min': '1.0'",
            "spec:types[IntMinMaxWrong]: unsupported string value for 'max': '1.0'",
            "spec:types[FloatMinMaxWrong]: unsupported string 'min/max' for 'float32'",
            "spec:types[DecimalMinMaxWrong]: unsupported string value for 'min': 'str'",
            "spec:types[DecimalMinMaxWrong]: unsupported string value for 'max': 'str'",
            "spec:types[TimestampWrong]: unsupported string value for 'max': '18:00:00'",
            "spec:types[DurationWrong]: unsupported string value for 'max': '18:00:00'",
            "spec:types[PeriodWrong]: unsupported string value for 'min': 'PT20S'",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void assertToken() {
        var outErrors = new ArrayList<String>();
        assertThrows(ValidationError.class, () -> {
            parser.parse("""
                    []
                    """, (errs) -> outErrors.addAll(errs));
        });
        assertThrows(ValidationError.class, () -> {
            parser.parse("""
                    {
                        "types": {
                            "T1": {
                                "fields": []
                            }
                        }
                    }
                    """, (errs) -> outErrors.addAll(errs));
        });
        assertThrows(ValidationError.class, () -> {
            parser.parse("""
                    {
                        "funcs": {
                            "f1": []
                        }
                    }
                    """, (errs) -> outErrors.addAll(errs));
        });
        assertThrows(ValidationError.class, () -> {
            parser.parse("""
                    {
                        "funcs": {
                            "f1": {
                                "params": []
                            }
                        }
                    }
                    """, (errs) -> outErrors.addAll(errs));
        });
        assertThrows(ValidationError.class, () -> {
            parser.parse("""
                    {
                        "funcs": {
                            "f1": {
                                "throws": "SomeVal"
                            }
                        }
                    }
                    """, (errs) -> outErrors.addAll(errs));
        });

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec: missing start",
            "spec:types[T1]: prop 'fields' is not object",
            "spec:funcs[f1]: func definition is not object",
            "spec:funcs[f1]: prop 'params' is not object",
            "spec:funcs[f1]: prop 'throws' is not array"
        });
    }

    @Test
    void typesHydration() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "types": {
                "T1": "T2",
                "T2": "integer",
                "T3": "unknown",
                "T4": "T5",
                "T5": "T4"
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: custom type 'T2' must be defined before its reference",
            "spec:types[T3]: unknown type 'unknown'",
            "spec:types[T4]: custom type 'T5' must be defined before its reference"
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFtn3rev2_0() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "2.0"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray())
                .usingRecursiveComparison()
                .isEqualTo(new String[] {"spec: unsupported ftn3rev: '2.0'"});

        assertNull(ifaceSpec);
    }

    @Test
    void validationFtn3rev1_999() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.999"
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray())
                .usingRecursiveComparison()
                .isEqualTo(new String[] {"spec: unsupported ftn3rev: '1.999'"});

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_0() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.0",
            "inherit": "com.example.import1:3.1",
            "imports": [
                "com.example.import1:1.0",
                "com.example.import2:2.1",
                "com.example.import3:1.9999"
            ],
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "T14": {
                    "type": "integer",
                    "min": 2,
                    "max": 1
                },
                "T15": {
                    "type": "number",
                    "min": 2.00000000000001,
                    "max": 1.99999999999999
                },
                "T16": {
                    "type": "string",
                    "minlen": -1,
                    "maxlen": -2
                },
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                },
                "Twrongclass": {
                    "type": "integer",
                    "class": "float32"
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                },
                "f3": {
                    "params": { "f": "string" },
                    "result": { "r": "string" },
                    "rawupload": true,
                    "rawresult": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec: cannot inherit spec of incompatible ftn3rev: 'com.example.import1:3.1'",
            "spec: cannot import spec of incompatible ftn3rev: 'com.example.import2:2.1'",
            "spec: cannot import spec of incompatible ftn3rev: 'com.example.import3:1.9999'",
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[T14]: 'min' must not be greater than 'max'",
            "spec:types[T15]: 'min' must not be greater than 'max'",
            "spec:types[T16]: 'minlen' must not be greater than 'maxlen'",
            "spec:types[T16]: 'minlen' cannot be less than 0",
            "spec:types[T16]: 'maxlen' cannot be less than 0",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            "spec:types[Twrongclass]: storage 'class' of 'float32' cannot be used with type of 'integer'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec:funcs[f3]: prop 'rawupload' cannot be used with 'params'",
            "spec:funcs[f3]: prop 'rawresult' cannot be used with 'result'",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
            "spec: result type instead of result variables requires FTN3 rev 1.7 or above",
            "spec: type variation requires FTN3 rev 1.6 or above",
            "spec: 'elemtype' in 'map' requires FTN3 rev 1.6 or above",
            "spec: 'enum' type requires FTN3 rev 1.6 or above",
            "spec: 'set' type requires FTN3 rev 1.6 or above",
            "spec: 'minlen'/'maxlen' for 'string' type requires FTN3 rev 1.5 or above",
            "spec: 'seclvl' requires FTN3 rev 1.3 or above",
            "spec: 'MessageSignature' constraint requires FTN3 rev 1.2 or above",
            "spec: 'ftn3rev' requires FTN3 rev 1.1 or above",
            "spec: 'types' requires FTN3 rev 1.1 or above",
            "spec: 'imports' requires FTN3 rev 1.1 or above",
            "spec: 'any' type requires FTN3 rev 1.1 or above",
            "spec: 'BiDirectChannel' constraint requires FTN3 rev 1.1 or above",
            "spec: 'heavy' requires FTN3 rev 1.1 or above"
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_0_part2() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "inherit": "com.example.import1:1.999",
            "funcs": {
                "f1": {
                    "result": {
                        "i": {
                            "type": "integer"
                        }
                    }
                }
            },
            "requires": [ "BinaryData"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec: cannot inherit spec of incompatible ftn3rev: 'com.example.import1:1.999'",
            "spec: 'BinaryData' constraint requires FTN3 rev 1.9 or above"
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_0_part3() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": {
                "f1": {
                    "result": {
                        "i": {
                            "type": "data"
                        }
                    }
                }
            }
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'data' type requires FTN3 rev 1.9 or above"
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_1() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.1",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
            "spec: result type instead of result variables requires FTN3 rev 1.7 or above",
            "spec: type variation requires FTN3 rev 1.6 or above",
            "spec: 'elemtype' in 'map' requires FTN3 rev 1.6 or above",
            "spec: 'enum' type requires FTN3 rev 1.6 or above",
            "spec: 'set' type requires FTN3 rev 1.6 or above",
            "spec: 'minlen'/'maxlen' for 'string' type requires FTN3 rev 1.5 or above",
            "spec: 'seclvl' requires FTN3 rev 1.3 or above",
            "spec: 'MessageSignature' constraint requires FTN3 rev 1.2 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_2() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.2",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
            "spec: result type instead of result variables requires FTN3 rev 1.7 or above",
            "spec: type variation requires FTN3 rev 1.6 or above",
            "spec: 'elemtype' in 'map' requires FTN3 rev 1.6 or above",
            "spec: 'enum' type requires FTN3 rev 1.6 or above",
            "spec: 'set' type requires FTN3 rev 1.6 or above",
            "spec: 'minlen'/'maxlen' for 'string' type requires FTN3 rev 1.5 or above",
            "spec: 'seclvl' requires FTN3 rev 1.3 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_3() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.3",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
            "spec: result type instead of result variables requires FTN3 rev 1.7 or above",
            "spec: type variation requires FTN3 rev 1.6 or above",
            "spec: 'elemtype' in 'map' requires FTN3 rev 1.6 or above",
            "spec: 'enum' type requires FTN3 rev 1.6 or above",
            "spec: 'set' type requires FTN3 rev 1.6 or above",
            "spec: 'minlen'/'maxlen' for 'string' type requires FTN3 rev 1.5 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_5() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.5",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
            "spec: result type instead of result variables requires FTN3 rev 1.7 or above",
            "spec: type variation requires FTN3 rev 1.6 or above",
            "spec: 'elemtype' in 'map' requires FTN3 rev 1.6 or above",
            "spec: 'enum' type requires FTN3 rev 1.6 or above",
            "spec: 'set' type requires FTN3 rev 1.6 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_6() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.6",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
            "spec: result type instead of result variables requires FTN3 rev 1.7 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_7() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.7",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
            "spec: 'maxreqsize'/'maxrspsize' requires FTN3 rev 1.8 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_8() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.8",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                },
                "Tkeytype": {
                    "type": "map",
                    "keytype": "string"
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'keytype' in 'map' requires FTN3 rev 1.10 or above",
            "spec: 'data' type requires FTN3 rev 1.9 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_9() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.9",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "T14": {
                    "type": "string",
                    "regex": "^[a-z]{1,10}\\\\.[A-Z]{1,10}$",
                    "samples": [
                        "a.A",
                        "afghij.EFGIJ",
                        "abcdefghij.ABCDEFGHIJ"
                    ]
                },
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                },
                "Tkeytype": {
                    "type": "map",
                    "keytype": "string"
                }
            },
            "events": {
                "e1": {
                    "params": {
                        "e_any": "any"
                    }
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
            "spec: 'minlen'/'maxlen' for 'map' type requires FTN3 rev 1.10 or above",
            "spec: 'samples' type constraint requires FTN3 rev 1.10 or above",
            "spec: 'events' section requires FTN3 rev 1.10 or above",
            "spec: 'data' binary type requires 'BinaryData' constraint before FTN3 rev 1.10",
            "spec: 'decimal' type requires FTN3 rev 1.10 or above",
            "spec: 'keytype' in 'map' requires FTN3 rev 1.10 or above",
        });

        assertNull(ifaceSpec);
    }

    @Test
    void validationFailures1_10() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "types": {
                "T1": {
                    "type": "string",
                    "min": 1,
                    "minlen": 2
                },
                "T2": {
                    "type": "string",
                    "max": 1,
                    "maxlen": 2
                },
                "T3": {
                    "type": "integer",
                    "maxlen": 1
                },
                "T4": {
                    "type": "integer",
                    "minlen": 1
                },
                "T5": {
                    "type": "integer",
                    "regex": "str"
                },
                "T6": {
                    "type": "integer",
                    "fields": {
                        "f1": "map"
                    }
                },
                "T7": {
                    "type": "integer",
                    "elemtype": "integer"
                },
                "T8": {
                    "type": "integer",
                    "items": ["123"]
                },
                "T9": {
                    "type": "enum"
                },
                "T10": {
                    "type": "set"
                },
                "T11": {
                    "type": "map"
                },
                "T12": {
                    "type": "map",
                    "elemtype": "integer",
                    "minlen": 1,
                    "maxlen": 2
                },
                "T13": ["integer", "string"],
                "TMapFields": {
                    "type": "map",
                    "fields": { "f": "any" }
                },
                "T14": {
                    "type": "TMapFields",
                    "keytype": "string",
                    "elemtype": "integer"
                },
                "T15": {
                    "type": "TMapFields",
                    "minlen": 1
                },
                "T16": {
                    "type": "TMapFields",
                    "maxlen": 2
                },
                "T17": {
                    "type": "string",
                    "regex": "^[a-z]{1,10}\\\\.[A-Z]{1,10}$",
                    "samples": [
                        "a.A",
                        "afghij.EFGIJ",
                        "afghij.EFGIJ123",
                        "abcdefghij.ABCDEFGHIJ",
                        "abcdefghij.ABCDEFGHIJK"
                    ]
                },
                "TdecimalMaxlen": {
                    "type": "decimal",
                    "maxlen": 1
                },
                "TdecimalMinlen": {
                    "type": "decimal",
                    "minlen": 1
                },
                "MinMaxOutsideClass": {
                    "type": "decimal",
                    "class": "3.1",
                    "min": "-100.0",
                    "max": "100.0"
                },
                "MinMaxInsideClass": {
                    "type": "decimal",
                    "class": "3.1",
                    "min": "-99.9",
                    "max": "99.9"
                },
                "KetTypeInt": {
                    "type": "array",
                    "keytype": "integer"
                }
            },
            "events": {
                "e1": {
                    "params": {
                        "e_any": "any"
                    },
                    "result": "integer",
                    "rawupload": true,
                    "rawresult": true,
                    "maxreqsize": "1M",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true,
                    "throws": ["SomeError"]
                },
                "e2": {
                    "result": { "r": "integer" }
                }
            },
            "funcs": {
                "f1": {
                    "params": {
                        "p_any": "any",
                        "p_data": "data",
                        "p_enum": "enum",
                        "p_set": "set"
                    },
                    "maxreqsize": "1M"
                },
                "f2": {
                    "result": "integer",
                    "maxrspsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "MessageSignature", "BiDirectChannel"]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:types[T1]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T2]: 'min'/'max' is supported only for 'number', 'integer' and 'decimal'",
            "spec:types[T3]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T4]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[T5]: 'regex' is supported only for 'string'",
            // "spec:types[T6]: 'map' type can be used only in custom type details",
            "spec:types[T6]: 'fields' is supported only for 'map'",
            "spec:types[T7]: 'elemtype' is supported only for 'map' and 'array'",
            "spec:types[T8]: 'items' is supported only for 'enum' and 'set'",
            "spec:types[T9]: 'enum' and 'set' require 'items'",
            "spec:types[T10]: 'enum' and 'set' require 'items'",
            "spec:types[T14]: 'map' constraint 'fields' cannot be used with 'keytype'",
            "spec:types[T14]: 'map' constraint 'fields' cannot be used with 'elemtype'",
            "spec:types[T15]: 'map' constraint 'fields' cannot be used with 'minlen'",
            "spec:types[T16]: 'map' constraint 'fields' cannot be used with 'maxlen'",
            // "spec:types[T11]: 'map' requires 'fields' or 'elemtype'",
            "spec:types[T17]: 'samples' matching failed for: 'afghij.EFGIJ123'",
            "spec:types[T17]: 'samples' matching failed for: 'abcdefghij.ABCDEFGHIJK'",
            "spec:types[TdecimalMaxlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMaxlen]: 'TYPE_decimal' require 'class'",
            "spec:types[TdecimalMinlen]: 'minlen'/'maxlen' is supported only for 'string', 'array', 'data' and 'map'",
            "spec:types[TdecimalMinlen]: 'TYPE_decimal' require 'class'",
            "spec:types[MinMaxOutsideClass]: 'min' constraint cannot be less than storage 'class' min value",
            "spec:types[MinMaxOutsideClass]: 'max' constraint cannot be greater than storage 'class' max value",
            "spec:types[KetTypeInt]: 'keytype' base type can be either 'string' or ``enum``",
            "spec:types[KetTypeInt]: 'keytype' is supported only for 'map'",
            "spec:events[e1]: prop 'rawupload' cannot be used with 'params'",
            "spec:events[e1]: prop 'rawresult' cannot be used with 'result'",
            "spec:events[e1]: prop 'result' is not allowed for events",
            "spec:events[e1]: prop 'rawupload' is not allowed for events",
            "spec:events[e1]: prop 'rawresult' is not allowed for events",
            "spec:events[e1]: prop 'throws' is not allowed for events",
            "spec:events[e1]: prop 'maxrspsize' is not allowed for events",
            "spec:events[e2]: prop 'result' is not allowed for events",
            "spec:funcs[f1]: 'data' type can be used only in custom type details",
            "spec:funcs[f1]: 'enum' type can be used only in custom type details",
            "spec:funcs[f1]: 'set' type can be used only in custom type details",
        });

        assertNull(ifaceSpec);
    }
}
