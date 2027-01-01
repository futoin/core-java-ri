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

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.futoin.api.spec.DateTime;
import org.futoin.api.spec.TransitSpec;

/**
 * A namespace for TransitSpec.Value implementations
 * @hidden
 */
final class ValueRI {
    /** ignore */
    private ValueRI() {}

    /**
     * Null value implementation
     */
    static final class NullValue implements TransitSpec.Value {
        /**
         * C-tor
         */
        NullValue() {}

        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_null;
        }

        /**
         * {@inheritDoc}
         */
        public boolean isNull() {
            return true;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return "(null)";
        }
    }

    /**
     * Boolean value implementation
     * @param rawValue raw value
     */
    static final record BoolValue(boolean rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_bool;
        }

        /**
         * {@inheritDoc}
         */
        public boolean asBool() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return Boolean.toString(rawValue);
        }
    }

    /**
     * Int value implementation
     * @param rawValue raw value
     */
    static final record IntValue(int rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_int;
        }

        /**
         * {@inheritDoc}
         */
        public int asInt() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public long asLong() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return Integer.toString(rawValue);
        }
    }

    /**
     * Long value implementation
     * @param rawValue raw value
     */
    static final record LongValue(long rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_long;
        }

        /**
         * {@inheritDoc}
         */
        public long asLong() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return Long.toString(rawValue);
        }
    }

    /**
     * Float value implementation
     * @param rawValue raw value
     */
    static final record FloatValue(float rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_float;
        }

        /**
         * {@inheritDoc}
         */
        public float asFloat() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public double asDouble() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return Float.toString(rawValue);
        }
    }

    /**
     * Double value implementation
     * @param rawValue raw value
     */
    static final record DoubleValue(double rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_double;
        }

        /**
         * {@inheritDoc}
         */
        public double asDouble() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return Double.toString(rawValue);
        }
    }

    /**
     * Decimal value implementation
     * @param rawValue raw value
     */
    static final record DecimalValue(BigDecimal rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_decimal;
        }

        /**
         * {@inheritDoc}
         */
        public BigDecimal asDecimal() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String asString() {
            return rawValue.toString();
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return asString();
        }
    }

    /**
     * String value implementation
     * @param rawValue raw value
     */
    static final record StringValue(String rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_string;
        }

        /**
         * {@inheritDoc}
         */
        public String asString() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public byte[] asData() {
            try {
                return Base64.getUrlDecoder().decode(rawValue);
            } catch (IllegalArgumentException ex) {
                return Base64.getDecoder().decode(rawValue);
            }
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return rawValue;
        }
    }

    /**
     * Binary data value implementation
     * @param rawValue raw value
     */
    static final record DataValue(byte[] rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_data;
        }

        /**
         * {@inheritDoc}
         */
        public byte[] asData() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String asString() {
            return new String(Base64.getUrlEncoder().encode(rawValue), StandardCharsets.UTF_8);
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return asString();
        }
    }

    /**
     * Datetime value implementation
     * @param rawValue raw value
     */
    static final record DateTimeValue(DateTime rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_datetime;
        }

        /**
         * {@inheritDoc}
         */
        public DateTime asDateTime() {
            return rawValue;
        }

        /**
         * {@inheritDoc}
         */
        public String asString() {
            return rawValue.toString();
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            return asString();
        }
    }

    /**
     * Sequence value implementation
     * @param rawValue raw value
     */
    static final record SequenceValue(TransitSpec.Value[] rawValue) implements TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_seq;
        }

        /**
         * {@inheritDoc}
         */
        public TransitSpec.Value getItem(int idx) {
            return rawValue[idx];
        }

        /**
         * {@inheritDoc}
         */
        public int itemCount() {
            return rawValue.length;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            var sb = new StringBuilder();
            sb.append("[");
            for (int i = 0, c = rawValue.length; i < c; ++i) {
                sb.append(rawValue[i].toString());
            }
            sb.append("]");
            return sb.toString();
        }
    }

    /**
     * Map value implementation
     *
     * @param keys map keys
     * @param rawValue raw values
     * @param lookup valid lookup map or null
     */
    static final record MapValue(String[] keys, TransitSpec.Value[] rawValue, Map<String, TransitSpec.Value> lookup)
            implements TransitSpec.Value {
        public static int HASH_MAP_THRESHOLD = 16;

        /**
         * Conditionally  create lookup map
         * @param keys map keys
         * @param rawValue raw values
         * @return lookup map or null
         */
        private static Map<String, TransitSpec.Value> makeLookup(String[] keys, TransitSpec.Value[] rawValue) {
            if (keys.length > HASH_MAP_THRESHOLD) {
                var map = new HashMap<String, TransitSpec.Value>();

                for (int i = keys.length - 0; i >= 0; --i) {
                    map.put(keys[i], rawValue[i]);
                }

                return map;
            }

            return null;
        }

        /**
         * When parsed according to schema order
         * @param keys map keys
         * @param rawValue raw values
         */
        public MapValue(String[] keys, TransitSpec.Value[] rawValue) {
            this(keys, rawValue, makeLookup(keys, rawValue));
        }

        /**
         * Pre-created map when schema is not known.
         * @param map the map as parsed
         */
        public MapValue(Map<String, TransitSpec.Value> map) {
            this(new String[map.size()], new TransitSpec.Value[map.size()], map);

            map.forEach(new java.util.function.BiConsumer<String, TransitSpec.Value>() {
                int index = 0;

                @Override
                public void accept(String k, TransitSpec.Value v) {
                    keys[index] = k;
                    rawValue[index] = v;
                    ++index;
                }
            });
        }

        /**
         * {@inheritDoc}
         */
        public StorageType storageType() {
            return StorageType.T_map;
        }

        /**
         * {@inheritDoc}
         */
        public TransitSpec.Value getItem(int idx) {
            return rawValue[idx];
        }

        /**
         * {@inheritDoc}
         */
        public TransitSpec.Value getItem(String name) {
            var lookup = this.lookup;
            if (lookup != null) {
                return lookup.get(name);
            }

            var keys = this.keys;
            for (var i = keys.length - 1; i >= 0; --i) {
                if (keys[i].equals(name)) {
                    return rawValue[i];
                }
            }

            return null;
        }

        /**
         * {@inheritDoc}
         */
        public String getName(int idx) {
            return keys[idx];
        }

        /**
         * {@inheritDoc}
         */
        public int itemCount() {
            return rawValue.length;
        }

        /**
         * {@inheritDoc}
         */
        public String toString() {
            var sb = new StringBuilder();
            sb.append("[");
            for (int i = 0, c = rawValue.length; i < c; ++i) {
                sb.append(keys[i]);
                sb.append(":");
                sb.append(rawValue[i].toString());
            }
            sb.append("]");
            return sb.toString();
        }
    }
}
