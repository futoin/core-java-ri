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
    final JsonFactory jsonFactory =
            JsonFactory.builder().recyclerPool(JsonRecyclerPools.nonRecyclingPool()).build();
    final SpecParser parser =
            new SpecParserRI(jsonFactory, (ifacever, loaderErrors) -> mockIfaceSpec(ifacever));

    IfaceSpec mockIfaceSpec(String ifacever) {
        var parts = ifacever.split(":");
        var iface = parts[0];
        var version = parts[1];
        if (iface.equals("missing")) {
            return null;
        }
        var verParts = version.split("\\.");
        var major = Integer.parseInt(verParts[0]);
        var minor = Integer.parseInt(verParts[1]);
        return new IfaceSpecRI(
                ifacever,
                iface,
                new IfaceSpecRI.Version(version, major, minor),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty(),
                Optional.empty());
    }

    @Test
    void complexTest() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1.10",
            "inherit": "com.example.base:2.34",
            "imports": [
                "com.example.import1:1.0",
                "com.example.import2:2.1"
            ],
            "types": {
                "CustomAlias" : "integer",
                "CustomVariant" : ["integer", "boolean"],
                "CustomInteger": {
                    "type": "integer",
                    "min": 1,
                    "max": 1000000000000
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
                "CustomerArray": {
                    "type": "array",
                    "minlen": 1,
                    "maxlen": 20,
                    "elemtype": "CustomAlias"
                },
                "CustomerMapElements": {
                    "type": "map",
                    "elemtype": ["CustomInteger", "CustomString"]
                },
                "CustomerMapFields": {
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
                "CustomerData": {
                    "type": "data",
                    "minlen": 1,
                    "maxlen": 20
                },
                "CustomerEnum": {
                    "type": "enum",
                    "items": [123, "Some Value"]
                },
                "CustomerEnum": {
                    "type": "set",
                    "items": [123, "Some Value", 345]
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
                            "type": "integer",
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
                        }
                    },
                    "results": {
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
                    "rawupload": true,
                    "maxreqsize": "512B",
                    "maxrspsize": "128K",
                    "seclvl": "SomeLevel",
                    "desc": "Func Desc"
                },
                "resultAlias": {
                    "results": "CustomString"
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
        """,
                        outErrors);

        outErrors.forEach(ve -> System.err.println(ve.getErrorInfo()));

        assertTrue(outErrors.isEmpty());
        assertNotNull(ifaceSpec);

        assertThat(ifaceSpec.types()).hasValueSatisfying(map -> assertThat(map).hasSize(10));
        assertThat(ifaceSpec.funcs()).hasValueSatisfying(map -> assertThat(map).hasSize(3));
        assertThat(ifaceSpec.inherit())
                .hasValueSatisfying(spec -> assertThat(spec.iface()).isEqualTo("com.example.base"));
        assertThat(ifaceSpec.imports()).hasValueSatisfying(list -> assertThat(list).hasSize(2));
        assertThat(ifaceSpec.desc())
                .hasValueSatisfying(str -> assertThat(str).isEqualTo("Test Desc"));
        assertThat(ifaceSpec.requires())
                .hasValueSatisfying(
                        map -> assertThat(map).hasSize(2).contains("SecureChannel", "BinaryData"));

        // Test frozen
        // ---
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.types().get().put("fail", null);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.funcs().get().put("fail", null);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.imports().get().add(ifaceSpec);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.requires().get().add("fail");
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    var type = ifaceSpec.types().get().get("CustomVariant");
                    type.variation().get().add(type);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    var type = ifaceSpec.types().get().get("CustomerMapElements");
                    type.elemtype().get().variation().get().add(type);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    var type = ifaceSpec.types().get().get("CustomerMapFields");
                    type.fields().get().get("variant_field").type().variation().get().add(type);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    var type = ifaceSpec.types().get().get("CustomerEnum");
                    type.items().get().add(new ValueRI.IntValue(123));
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.funcs().get().get("customFunc").params().get().put("fail", null);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.funcs().get().get("customFunc").results().get().put("fail", null);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec
                            .funcs()
                            .get()
                            .get("customFunc")
                            .results()
                            .get()
                            .get("res_variant")
                            .type()
                            .variation()
                            .get()
                            .add(null);
                });
        assertThrows(
                UnsupportedOperationException.class,
                () -> {
                    ifaceSpec.funcs().get().get("customFunc").throwsList().get().add("fail");
                });
    }

    @Test
    void invalidIfaceIdentifier() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.Test",
            "version": "1.23"
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals(
                "spec: invalid iface name: 'com.example.Test'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidIfaceTypes() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": [ "com.example.Test" ],
            "version": [ "1.23" ]
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'iface' is not string", outErrors.get(0).getErrorInfo());
        assertEquals("spec: prop 'version' is not string", outErrors.get(1).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidVersion() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23.1"
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: invalid iface version: '1.23.1'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidFtn3Rev() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "ftn3rev": "1"
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: invalid iface ftn3rev: '1'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidTypes() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "types": []
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'types' is not object", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidFuncs() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": []
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'funcs' is not object", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidInherit() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "inherit": []
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'inherit' is not string", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void unknownInherit() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "inherit": "missing:1.0"
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals(
                "spec: Failed to load spec parent:'missing:1.0'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidImports() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "imports": "missing:1.0"
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'imports' is not array", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidImportsNested() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "imports": [123]
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'imports' item is not string", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void missingImports() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "imports": [ "missing:1.0" ]
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals(
                "spec: Failed to load spec import:'missing:1.0'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidRequires() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "requires": "Invalid"
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: 'requires' is not array", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void invalidRequiresNested() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "requires": [ 123 ]
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals("spec: prop 'requires' item is not string", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void duplicateRequires() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "requires": [ "SecureChannel", "SecureChannel" ]
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals(
                "spec: duplicate requires item: 'SecureChannel'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void unknownKey() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "wrong_key": [ "SecureChannel", "SecureChannel" ]
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertEquals(
                "spec: unknown FTN3 spec section: 'wrong_key'", outErrors.get(0).getErrorInfo());
        assertNull(ifaceSpec);
    }

    @Test
    void emptyTypesFuncs() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": {},
            "types": {}
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().map(v -> v.getErrorInfo()).toArray())
                .isEqualTo(new String[] {"spec: funcs is empty", "spec: types is empty"});
        assertNull(ifaceSpec);
    }

    @Test
    void wrongAttributeTypes() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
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
                "T2": {
                    "type": "string",
                    "minlen": "123"
                }
            }
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().map(v -> v.getErrorInfo()).toArray())
                .isEqualTo(
                        new String[] {
                            "spec:funcs[f1]: prop 'maxreqsize' is not string",
                            "spec:funcs[f2]: prop 'maxrspsize' has invalid format",
                            "spec:funcs[f2]: prop 'heavy' can be set only to true",
                            "spec:funcs[f2]: Unknown FTN3 func property: 'unknown_key'",
                            "spec:types[T1]: unsupported value for 'min'",
                            "spec:types[T2]: unsupported value for 'minlen'"
                        });
        assertNull(ifaceSpec);
    }

    @Test
    void wrongTypesCases() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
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
                }
            }
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().map(v -> v.getErrorInfo()).toArray())
                .isEqualTo(
                        new String[] {
                            "spec:types[t1]: invalid type name: 't1'",
                            "spec:types[T2]: prop 'type variation in type alias' item is not string",
                            "spec:types[T2]: type variation is empty",
                            "spec:types[T3]: type in variation duplicate: 'integer'",
                            "spec:types[T4]: prop 'type' is not string",
                            "spec:types[T4]: type attribute is required",
                            "spec:types[T5]:fields[F1]: invalid field name: 'F1'",
                            "spec:types[T5]:fields[F1]: field type is undefined",
                            "spec:types[T5]:fields[f2]: unknown FTN3 type field property: 'unknown_key'",
                            "spec:types[T5]: invalid 'items' value",
                            "spec:types[T5]: invalid 'items' value",
                            "spec:types[T6]: prop 'fields' is empty",
                            "spec:types[T6]: 'items' is empty",
                            "spec:types[T7]: 'items' is not array",
                            "spec:types[T7]: Unknown FTN3 type property: 'unknown_key'"
                        });
        assertNull(ifaceSpec);
    }

    @Test
    void wrongFuncsCases() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
        {
            "iface": "com.example.test",
            "version": "1.23",
            "funcs": {
                "F1": {
                    "params": {
                        "P1": {
                            "unknown_key": true
                        }
                    },
                    "results": 123
                },
                "f2": {
                    "results": {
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
                    "results": {},
                    "throws": ["Error", "Error"]
                }
            }
        }
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().map(v -> v.getErrorInfo()).toArray())
                .isEqualTo(
                        new String[] {
                            "spec:funcs[F1]: invalid func name: 'F1'",
                            "spec:funcs[F1]:params[P1]: invalid param name: 'P1'",
                            "spec:funcs[F1]:params[P1]: unknown FTN3 func param property: 'unknown_key'",
                            "spec:funcs[F1]:params[P1]: param type is undefined",
                            "spec:funcs[F1]: prop 'params' is empty",
                            "spec:funcs[F1]: prop 'results' has invalid format",
                            "spec:funcs[f2]:results[R1]: invalid result name: 'R1'",
                            "spec:funcs[f2]:results[r2]: unknown FTN3 func result property: 'unknown_key'",
                            "spec:funcs[f2]:results[r2]: result type is undefined",
                            "spec:funcs[f2]: prop 'throws' item is not string",
                            "spec:funcs[f2]: prop 'throws' is empty",
                            "spec:funcs[f3]: prop 'results' is empty",
                            "spec:funcs[f3]: duplicate throws item: 'Error'"
                        });
        assertNull(ifaceSpec);
    }

    @Test
    void assertToken() {
        var outErrors = new ArrayList<ValidationError>();
        assertThrows(
                ValidationError.class,
                () -> {
                    parser.parse(
                            """
                    []
                    """,
                            outErrors);
                });
        assertThrows(
                ValidationError.class,
                () -> {
                    parser.parse(
                            """
                    {
                        "types": {
                            "T1": {
                                "fields": []
                            }
                        }
                    }
                    """,
                            outErrors);
                });
        assertThrows(
                ValidationError.class,
                () -> {
                    parser.parse(
                            """
                    {
                        "funcs": {
                            "f1": []
                        }
                    }
                    """,
                            outErrors);
                });
        assertThrows(
                ValidationError.class,
                () -> {
                    parser.parse(
                            """
                    {
                        "funcs": {
                            "f1": {
                                "params": []
                            }
                        }
                    }
                    """,
                            outErrors);
                });
        assertThrows(
                ValidationError.class,
                () -> {
                    parser.parse(
                            """
                    {
                        "funcs": {
                            "f1": {
                                "throws": "SomeVal"
                            }
                        }
                    }
                    """,
                            outErrors);
                });

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().map(v -> v.getErrorInfo()).toArray())
                .isEqualTo(
                        new String[] {
                            "spec: missing start",
                            "spec:types[T1]: prop 'fields' is not object",
                            "spec:spec:funcs[f1]: func definition is not object",
                            "spec:spec:spec:funcs[f1]: prop 'params' is not object",
                            "spec:spec:spec:spec:funcs[f1]: prop 'throws' is not array"
                        });
    }

    @Test
    void typesHydration() {
        var outErrors = new ArrayList<ValidationError>();
        var ifaceSpec =
                parser.parse(
                        """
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
        """,
                        outErrors);

        assertFalse(outErrors.isEmpty());
        assertThat(outErrors.stream().map(v -> v.getErrorInfo()).toArray())
                .isEqualTo(
                        new String[] {
                            "types[T1]: custom type 'T2' must be defined before its reference",
                            "types[T3]: unknown type 'unknown'",
                            "types[T4]: custom type 'T5' must be defined before its reference"
                        });

        assertNull(ifaceSpec);
    }
}
