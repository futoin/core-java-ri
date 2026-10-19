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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class SpecToolRICompatTest {
    SpecToolRI specTool;
    SpecParserRI parser;

    @BeforeEach
    void setup() throws Throwable {
        specTool = new SpecToolRI(true);
        specTool.addFileProvider();
        specTool.addSpecDir(
                SpecToolRITest.class.getResource("/testrepo/README.txt").toURI());

        parser = new SpecParserRI(specTool);
    }

    @Test
    void checkRepoCompat_1_0() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = specTool.loadIface("com.example.test:1.0", (errs) -> outErrors.addAll(errs))
                .orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            parser.validate(ifaceSpec, (errs) -> outErrors.addAll(errs));
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {});
        assertTrue(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void checkRepoCompat_1_1() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = specTool.loadIface("com.example.test:1.1", (errs) -> outErrors.addAll(errs))
                .orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {});
        assertTrue(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void missingPrev() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.3",
            "ftn3rev": "1.9",
            "imports": [
                "com.example.import:1.0"
            ],
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
            check = parser.checkBackwardCompat(ifaceSpec, null);
        }

        assertThat(outErrors.stream().toArray())
                .isEqualTo(new String[] {"spec: Failed to load the previous minor spec: 'com.example.test:1.2'"});
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void missingImport() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.9",
            "imports": [
                "com.example.import:1.99"
            ],
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray())
                .isEqualTo(new String[] {"spec: Failed to load spec import:'com.example.import:1.99'"});
        assertFalse(check);
        assertNull(ifaceSpec);
    }

    @Test
    void missingErrorHandler() {
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.9",
            "imports": [
                "com.example.import:1.99"
            ],
            "requires": [ "BinaryData" ]
        }
        """, null).orElse(null);

        assertNull(ifaceSpec);
    }

    @Test
    void missingFuncAndRequires() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.9",
            "imports": [
                "com.example.import:1.0"
            ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.test:1.1]: missing derived func: 'customResultPlain'",
            "spec:compat[com.example.test:1.1]: missing derived func: 'customAttr'",
            "spec:compat[com.example.test:1.1]: missing derived func: 'customFunc'",
            "spec:compat[com.example.test:1.1]: missing derived func: 'customResult'",
            "spec:compat[com.example.test:1.1]: missing base 'requires' in derived: 'BinaryData'"
        });
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void complextTest() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.10",
            "imports": [
                "com.example.import:1.0"
            ],
            "types": {
                "NewInt": {
                    "type": "integer",
                    "min": 1,
                    "max": 255
                },
                "NewNum": {
                    "type": "number",
                    "min": 1.0,
                    "max": 255.0
                },
                "NewString": {
                    "type": "string",
                    "minlen": 1,
                    "maxlen": 255,
                    "regex": "^abc+$"
                },
                "NewData": {
                    "type": "data",
                    "minlen": 1,
                    "maxlen": 255
                },
                "NewItems": {
                    "type": "set",
                    "items": [ 123, "SomeKey" ]
                },
                "NewFieldMap": {
                    "type": "map",
                    "fields": {
                        "field_int": "NewInt",
                        "field_variant": [ "NewNum", "NewString" ],
                        "field_items": [ "NewItems" ],
                        "field_opt": {
                            "type": "NewInt",
                            "optional": true
                        }
                    }
                },
                "NewElemMap": {
                    "type": "map",
                    "elemtype": "NewInt"
                },
                "NewVarElemMap": {
                    "type": "NewElemMap",
                    "keytype": "string",
                    "elemtype": [ "NewInt", "NewString"]
                },
                "NewArray": {
                    "type": "array",
                    "elemtype": [ "NewInt", "NewString"],
                    "minlen": 1,
                    "maxlen": 255
                }
            },
            "funcs": {
                "customFunc": {
                    "params": {
                        "param_plain_str": "any",
                        "param_int": [ "NewInt", "NewNum" ],
                        "param_string": "NewString",
                        "param_data": "NewData",
                        "param_map": "NewFieldMap",
                        "param_elem_map": "NewVarElemMap",
                        "param_array": "NewArray",
                        "param_any": [ "NewInt", "any" ],
                        "param_new_items": {
                            "type": "NewItems",
                            "default": []
                        },
                        "param_additional": {
                            "type": "NewString",
                            "default": "none"
                        }
                    },
                    "result": {
                        "result_plain_str": "string",
                        "result_int": "NewInt",
                        "result_string": "NewString",
                        "result_data": "NewData",
                        "result_map": "NewFieldMap",
                        "result_array": "NewArray",
                        "result_elem_map": "NewVarElemMap",
                        "result_new_items": "NewItems",
                        "result_additional": "NewString"
                    }
                },
                "customResult": {
                    "result": "NewInt"
                },
                "customResultPlain": {
                    "result": "integer"
                },
                "customAttr": {
                    "maxreqsize": "1K",
                    "maxrspsize": "1K",
                    "rawupload": true,
                    "rawresult": true,
                    "seclvl": "BaseLevel"
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {});
        assertTrue(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void missingParamsResultAttr() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.10",
            "imports": [
                "com.example.import:1.0"
            ],
            "types": {
                "NewInt": {
                    "type": "integer",
                    "min": 1,
                    "max": 255
                },
                "NewNum": {
                    "type": "number",
                    "min": 1.0,
                    "max": 255.0
                },
                "NewString": {
                    "type": "string",
                    "minlen": 1,
                    "maxlen": 255,
                    "regex": "^abc+$"
                },
                "NewData": {
                    "type": "data",
                    "minlen": 1,
                    "maxlen": 255
                },
                "NewItems": {
                    "type": "set",
                    "items": [ 123, "SomeKey" ]
                },
                "NewFieldMap": {
                    "type": "map",
                    "fields": {
                        "field_int": "NewInt",
                        "field_variant": [ "NewNum", "NewString" ],
                        "field_items": [ "NewItems" ],
                        "field_opt": {
                            "type": "NewInt",
                            "optional": true
                        }
                    }
                },
                "NewElemMap": {
                    "type": "map",
                    "elemtype": "NewInt"
                },
                "NewVarElemMap": {
                    "type": "map",
                    "elemtype": [ "NewInt", "NewString"]
                }
            },
            "funcs": {
                "customFunc": {
                },
                "customResult": {
                    "result": "NewInt"
                },
                "customResultPlain": {
                    "result": "integer"
                },
                "customAttr": {
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.test:1.1]:funcs[customFunc]: 'params' is missing in the derived specs",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]: 'result' variables are missing in the derived specs",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'maxreqsize' is missing in derived",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'maxrspsize' is missing in derived",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'rawupload' mismatch",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'rawresult' mismatch",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'seclvl' is missing in derived"
        });
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void incompatibleParamsResultAttr() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.9",
            "imports": [
                "com.example.import:1.0"
            ],
            "types": {
                "NewInt": {
                    "type": "integer",
                    "min": 1,
                    "max": 255
                },
                "NewNum": {
                    "type": "number",
                    "min": 1.0,
                    "max": 255.0,
                    "class": "float64"
                },
                "NewString": {
                    "type": "string",
                    "minlen": 1,
                    "maxlen": 255,
                    "regex": "^abc+$"
                },
                "NewData": {
                    "type": "data",
                    "minlen": 1,
                    "maxlen": 255
                },
                "NewItems": {
                    "type": "set",
                    "items": [ 123, "SomeKey" ]
                },
                "NewFieldMap": {
                    "type": "map",
                    "fields": {
                        "field_int": "NewInt",
                        "field_variant": [ "NewNum", "NewString" ],
                        "field_items": [ "NewItems" ],
                        "field_opt": {
                            "type": "NewInt",
                            "optional": true
                        }
                    }
                },
                "NewElemMap": {
                    "type": "map",
                    "elemtype": "NewInt"
                },
                "NewVarElemMap": {
                    "type": "map",
                    "elemtype": [ "NewInt", "NewString"]
                },
                "NewArray": {
                    "type": "array",
                    "elemtype": [ "NewInt", "NewString"],
                    "minlen": 1,
                    "maxlen": 255
                }
            },
            "funcs": {
                "customFunc": {
                    "params": {
                        "param_other": "string",
                        "param_string": "NewString",
                        "param_int": "NewInt",
                        "param_data": "NewData",
                        "param_map": "NewFieldMap",
                        "param_elem_map": "NewVarElemMap",
                        "param_array": "NewArray",
                        "param_any": "any",
                        "param_new_items": "NewItems",
                        "param_additional": {
                            "type": "NewString",
                            "default": "none"
                        }
                    },
                    "result": {
                        "result_other": "string",
                        "result_string": "any",
                        "result_int": "NewInt",
                        "result_data": "NewData",
                        "result_map": "NewFieldMap",
                        "result_elem_map": "NewVarElemMap",
                        "result_new_items": "NewItems",
                        "result_additional": "NewString"
                    }
                },
                "customResult": {
                    "result": {
                        "result_int": "NewInt"
                    }
                },
                "customResultPlain": {
                    "result": "integer"
                },
                "customAttr": {
                    "maxreqsize": "512B",
                    "maxrspsize": "1M",
                    "seclvl": "DerivedLevel"
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_plain_str]: missing derived parameter",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_int]: item order mismatch: '2' != '1'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_string]: item order mismatch: '1' != '2'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: storage 'class' mismatch 'float32' = 'float64'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_new_items]: param ust have default value",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]: param 'param_other' must have default value",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_plain_str]: missing derived result variable",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_int]: item order mismatch: '2' != '1'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_string]: item order mismatch: '1' != '2'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_string]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: storage 'class' mismatch 'float64' = 'float32'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_array]: missing derived result variable",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]: item order mismatch: '5' != '6'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_new_items]: item order mismatch: '6' != '7'",
            "spec:compat[com.example.test:1.1]:funcs[customResult]: 'result' value is missing in the derived specs",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'maxreqsize' is smaller in derived",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'maxrspsize' is larger in derived",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'rawupload' mismatch",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'rawresult' mismatch",
            "spec:compat[com.example.test:1.1]:funcs[customAttr]: 'seclvl' mismatch in derived: 'BaseLevel' != 'DerivedLevel'"
        });
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void incompatibleTypesMissingConstraints() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.10",
            "imports": [
                "com.example.import:1.0"
            ],
            "types": {
                "NewInt": {
                    "type": "integer"
                },
                "NewNum": {
                    "type": "number"
                },
                "NewString": {
                    "type": "string"
                },
                "NewData": {
                    "type": "data"
                },
                "NewItems": {
                    "type": "set",
                    "items": [ 123, "SomeKey" ]
                },
                "NewFieldMap": {
                    "type": "map",
                    "fields": {
                        "field_int": "NewInt",
                        "field_variant": [ "NewNum", "NewString" ],
                        "field_items": [ "NewItems" ],
                        "field_opt": {
                            "type": "NewInt",
                            "optional": true
                        }
                    }
                },
                "NewElemMap": {
                    "type": "map",
                    "elemtype": "NewInt"
                },
                "NewVarElemMap": {
                    "type": "map",
                    "elemtype": [ "NewInt", "NewString"]
                },
                "NewArray": {
                    "type": "array",
                    "elemtype": [ "NewInt", "NewString"],
                    "minlen": 1,
                    "maxlen": 255
                },
                "ResItems": {
                    "type": "set",
                    "items": [ 123, "SomeKey" ]
                },
                "NewFieldMap": {
                    "type": "map",
                    "fields": {
                        "field_int": "NewInt",
                        "field_variant": [ "NewNum", "NewString" ],
                        "field_items": [ "NewItems" ],
                        "field_opt": {
                            "type": "NewInt",
                            "optional": true
                        }
                    }
                },
                "NewElemMap": {
                    "type": "map",
                    "elemtype": "NewInt"
                },
                "NewVarElemMap": {
                    "type": "map",
                    "elemtype": [ "NewInt", "NewString"]
                },
                "NewArray": {
                    "type": "array",
                    "elemtype": [ "NewInt", "NewString"],
                    "minlen": 1,
                    "maxlen": 255
                }
            },
            "funcs": {
                "customFunc": {
                    "params": {
                        "param_plain_str": "any",
                        "param_int": [ "NewInt", "NewNum" ],
                        "param_string": "NewString",
                        "param_data": "NewData",
                        "param_map": "NewFieldMap",
                        "param_elem_map": "NewVarElemMap",
                        "param_array": "NewArray",
                        "param_any": [ "NewInt", "any" ],
                        "param_new_items": {
                            "type": "NewItems",
                            "default": []
                        },
                        "param_additional": {
                            "type": "NewString",
                            "default": "none"
                        }
                    },
                    "result": {
                        "result_plain_str": "string",
                        "result_int": "NewInt",
                        "result_string": "NewString",
                        "result_data": "NewData",
                        "result_map": "NewFieldMap",
                        "result_array": "NewArray",
                        "result_elem_map": "NewVarElemMap",
                        "result_new_items": "NewItems",
                        "result_additional": "NewString"
                    }
                },
                "customResult": {
                    "result": "any"
                },
                "customResultPlain": {
                    "result": "integer"
                },
                "customAttr": {
                    "maxreqsize": "1K",
                    "maxrspsize": "1K",
                    "rawupload": true,
                    "rawresult": true,
                    "seclvl": "BaseLevel"
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_int]: original type has 'min' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_int]: original type has 'max' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_int]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_string]: original type has 'minlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_string]: original type has 'maxlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_string]: original type has 'regex' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_string]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_data]: original type has 'minlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_data]: original type has 'maxlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_data]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'min' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'max' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'min' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'max' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'min' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'max' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_array]:elemtype: original type has 'min' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_array]:elemtype: original type has 'max' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_array]:elemtype: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_array]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]:elemtype: original type has 'min' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]:elemtype: original type has 'max' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]:elemtype: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customResult]:result: not compatible base type",
        });
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void incompatibleTypesRestrictiveConstraints() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.10",
            "imports": [
                "com.example.import:1.0"
            ],
            "types": {
                "NewInt": {
                    "type": "integer",
                    "min": 2,
                    "max": 254
                },
                "NewNum": {
                    "type": "number",
                    "min": 1.1,
                    "max": 254.9
                },
                "NewString": {
                    "type": "string",
                    "minlen": 2,
                    "maxlen": 254,
                    "regex": "^abc+$"
                },
                "NewData": {
                    "type": "data",
                    "minlen": 2,
                    "maxlen": 254
                },
                "NewItems": {
                    "type": "set",
                    "items": [ "SomeKey", 123, "NewKey" ]
                },
                "NewFieldMap": {
                    "type": "map",
                    "fields": {
                        "field_int": "NewInt",
                        "field_variant": [ "NewNum", "NewString" ],
                        "field_opt": "NewInt",
                        "field_new": "NewInt"
                    }
                },
                "NewElemMap": {
                    "type": "map",
                    "elemtype": "NewInt"
                },
                "NewVarElemMap": {
                    "type": "map",
                    "keytype": "NewString",
                    "elemtype": [ "NewInt", "NewString"]
                },
                "NewArray": {
                    "type": "array",
                    "elemtype": [ "NewInt", "NewString"],
                    "minlen": 2,
                    "maxlen": 254
                },
                "PlainInt": {
                    "type": "integer"
                }
            },
            "funcs": {
                "customFunc": {
                    "params": {
                        "param_plain_str": "NewString",
                        "param_int": [ "NewInt", "NewNum" ],
                        "param_string": "NewString",
                        "param_data": "NewData",
                        "param_map": "NewFieldMap",
                        "param_elem_map": "NewVarElemMap",
                        "param_array": "NewArray",
                        "param_any": [ "NewInt", "any" ],
                        "param_new_items": {
                            "type": "NewItems",
                            "default": []
                        },
                        "param_additional": {
                            "type": "NewString",
                            "default": "none"
                        }
                    },
                    "result": {
                        "result_plain_str": "string",
                        "result_int": "NewInt",
                        "result_string": "NewString",
                        "result_data": "NewData",
                        "result_map": "NewVarElemMap",
                        "result_array": "NewArray",
                        "result_elem_map": "NewFieldMap",
                        "result_new_items": "NewItems",
                        "result_additional": "NewString"
                    }
                },
                "customResult": {
                    "result": "NewInt"
                },
                "customResultPlain": {
                    "result": "PlainInt"
                },
                "customAttr": {
                    "maxreqsize": "1K",
                    "maxrspsize": "1K",
                    "rawupload": true,
                    "rawresult": true,
                    "seclvl": "BaseLevel"
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_plain_str]: derived type has 'minlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_plain_str]: derived type has 'maxlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_plain_str]: derived type has 'regex' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_plain_str]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_int]: derived type has more restrictive 'min'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_int]: derived type has more restrictive 'max'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_int]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_string]: derived type has more restrictive 'minlen'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_string]: derived type has more restrictive 'maxlen'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_string]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_data]: derived type has more restrictive 'minlen'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_data]: derived type has more restrictive 'maxlen'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_data]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type has more restrictive 'min'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type has more restrictive 'max'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type has more restrictive 'min'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type has more restrictive 'max'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type is missing 'field_items' field",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type 'field_opt' field must be also optional",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: field order mismatch: '2' ! '3'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type has more restrictive 'min'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type has more restrictive 'max'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: derived type 'field_new' field must be optional",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:keytype: derived type has 'minlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:keytype: derived type has 'maxlen' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:keytype: derived type has 'regex' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:keytype: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:elemtype: derived type has more restrictive 'min'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:elemtype: derived type has more restrictive 'max'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]:elemtype: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_elem_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_array]: derived type has more restrictive 'minlen'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_array]: derived type has more restrictive 'maxlen'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_array]:elemtype: derived type has more restrictive 'min'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_array]:elemtype: derived type has more restrictive 'max'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_array]:elemtype: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_array]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_new_items]: derived interface has different order of 'items'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:params[param_new_items]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: original type has 'fields' constraint",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]: original type has restrictive 'elemtype'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_elem_map]: not compatible base type",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_new_items]: original type is missing `items` entry: 'StringValue[rawValue=NewKey]'",
            "spec:compat[com.example.test:1.1]:funcs[customFunc]:result[result_new_items]: not compatible base type",
        });
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }

    @Test
    void incompatibleTypesRegexSamples() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.test",
            "version": "1.2",
            "ftn3rev": "1.10",
            "imports": [
                "com.example.regex:1.0"
            ],
            "types": {
                "NewRegexSamples": {
                    "type": "string",
                    "regex": "^[a-z]{1,11}\\\\.[A-Z0-9]{1,11}$",
                    "samples": [
                        "a.A",
                        "afghij.EFGIJ",
                        "afghij.EFGIJ123",
                        "abcdefghij.ABCDEFGHIJ",
                        "abcdefghij.ABCDEFGHIJK"
                    ]
                },
                "NoRegexSamples": {
                    "type": "string",
                    "samples": [
                        "a.A",
                        "afghij.EFGIJ",
                        "afghij.EFGIJ123",
                        "abcdefghij.ABCDEFGHIJ",
                        "abcdefghij.ABCDEFGHIJK"
                    ]
                },
                "NoRegexSamples": {
                    "type": "integer",
                    "samples": [
                        "a.A",
                        "afghij.EFGIJ",
                        "afghij.EFGIJ123",
                        "abcdefghij.ABCDEFGHIJ",
                        "abcdefghij.ABCDEFGHIJK"
                    ]
                }
            },
            "funcs": {
                "regexFunc" : {
                    "params": {
                        "param_one" : "RegexSamples",
                        "param_two" : "NewRegexSamples"
                    },
                    "result": {
                        "result_one": "RegexSamples",
                        "result_two": "NewRegexSamples"
                    }
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.regex:1.0]:funcs[regexFunc]:result[result_two]: base 'samples' failed matching derived ``regex` for: 'afghij.EFGIJ123'",
            "spec:compat[com.example.regex:1.0]:funcs[regexFunc]:result[result_two]: base 'samples' failed matching derived ``regex` for: 'abcdefghij.ABCDEFGHIJK'",
            "spec:compat[com.example.regex:1.0]:funcs[regexFunc]:result[result_two]: not compatible base type",
            "spec:types[NoRegexSamples]: 'samples' is supported only for 'string'",
            "spec:types[NoRegexSamples]: 'samples' is supported only with 'regex' constraint",
        });
        assertFalse(check);
        assertNull(ifaceSpec);
    }

    @Test
    void incompatibleEvents() {
        var outErrors = new ArrayList<String>();
        var ifaceSpec = parser.parse("""
        {
            "iface": "com.example.events",
            "version": "1.1",
            "ftn3rev": "1.10",
            "events": {
                "evt2": {
                    "params": {
                        "p": "string"
                    }
                }
            },
            "funcs": {
                "evt": {
                    "params": {
                        "p": "string"
                    },
                    "maxreqsize": "1M",
                    "seclvl": "SomeLevel",
                    "heavy": true
                }
            },
            "requires": [ "BinaryData" ]
        }
        """, (errs) -> outErrors.addAll(errs)).orElse(null);
        boolean check = false;

        if (ifaceSpec != null) {
            check = parser.checkBackwardCompat(ifaceSpec, (errs) -> outErrors.addAll(errs));
        }

        assertThat(outErrors.stream().toArray()).usingRecursiveComparison().isEqualTo(new String[] {
            "spec:compat[com.example.events:1.0]:funcs[evt]: the original function is in 'events' section",
        });
        assertFalse(check);
        assertNotNull(ifaceSpec);
    }
}
