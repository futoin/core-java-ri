<pre>
Some spec
Version: 0.1DV
Date: 1901-01-01
Copyright: 2014-2026 FutoIn Project (https://futoin.org)
Authors: Some Author
</pre>

# Title

Some example spec. See [other spec](./other_spec.md).

## JSON Spec

Some example spec.

`Iface{`

    {
        "iface": "com.example.some.base",
        "version": "{ver}",
        "ftn3rev": "1.10"
    }


`}Iface`

## Relaxed JSON spec

Some example spec.

`Iface{`

    {
        iface: "com.example.some.import",
        version: "{ver}",
        ftn3rev: "1.10",
    }


`}Iface`


## YAML Spec

Some example spec.

`Iface{`

    iface: com.example.some.derived
    version: "{ver}"
    ftn3rev: "1.10"
    inherit: "com.example.some.base:{ver}"
    imports:
        - "com.example.some.import:{ver}"
    types:
        SomeInteger: integer
        SomeMap:
            type: map
            fields:
                field_int: integer
                field_str:
                    type: string
                    desc: Some desc
    events:
        SOME_EVENT:
            params:
                param_map: SomeMap
    funcs:
        someFunc:
            params:
                param_map: SomeMap
            result: SomeInteger


`}Iface`

## Schema

`Schema(example-futoin-request){`

    {
        "title" : "FutoIn request schema",
        "type" : "object",
        "required" : [ "f" ],
        "additionalProperties" : false,
        "properties" : {
            "f" : {
                "type" : "string",
                "pattern" : "^([a-z][a-z0-9]*)(\\.[a-z][a-z0-9]*)*:[0-9]+\\.[0-9]+:(([a-z][a-zA-Z0-9]*)|([A-Z]([A-Z0-9_]*[A-Z0-9])?))$",
                "description" : "Unique interface identifier, version and function identifier"
            },
            "p" : {
                "type" : "object",
                "additionalProperties" : false,
                "patternProperties" : {
                    "^[a-z][a-z0-9_]*$" : {}
                },
                "description" : "Parameters key-value pairs"
            },
            "rid" : {
                "type" : "string",
                "pattern" : "^(C|S|E)[a-zA-Z0-9_\\-]+$",
                "description" : "Optional request ID for multiplexing"
            },
            "forcersp" : {
                "type" : "boolean",
                "description" : "If present and true, force response to be sent, even if no result is expected"
            },
            "sec" : {
                "type" : "object",
                "description" : "Security-defined extension"
            },
            "obf" : {
                "type" : "object",
                "description" : "On-Behalf-oF user info",
                "additionalProperties" : true,
                "properties" : {
                    "lid" : {
                        "type" : "string",
                        "description" : "Local User ID"
                    },
                    "gid" : {
                        "type" : "string",
                        "description" : "Global User ID"
                    },
                    "slvl" : {
                        "type" : "string",
                        "description" : "User authentication security level"
                    },
                    "token" : {
                        "type" : "string",
                        "description" : "Original user token"
                    },
                    "trace_id" : {
                        "type" : "string",
                        "description" : "Associated tracing ID"
                    }
                }
            }
        }
    }

`}Schema`

## Broken schema

`Schema(example-broken){`

    {
        "some": "value"
    }

`}Schema`

=END OF SPEC=