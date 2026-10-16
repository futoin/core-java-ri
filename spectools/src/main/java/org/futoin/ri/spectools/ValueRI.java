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

import java.math.BigDecimal;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import org.futoin.api.ExtError;
import org.futoin.api.spec.TransitSpec;

/**
 * A namespace for TransitSpec.Value implementations
 * @hidden
 */
final class ValueRI {
    /** ignore */
    private ValueRI() {}

    /**
     * ValueRI base with default methods
     */
    interface BaseValue extends TransitSpec.Value {
        /**
         * {@inheritDoc}
         */
        default boolean isNull() {
            return false;
        }

        /**
         * {@inheritDoc}
         */
        default boolean asBool() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asBool() call");
        }

        /**
         * {@inheritDoc}
         */
        default int asInt() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asInt() call");
        }

        /**
         * {@inheritDoc}
         */
        default long asLong() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asLong() call");
        }

        /**
         * {@inheritDoc}
         */
        default float asFloat() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asFloat() call");
        }

        /**
         * {@inheritDoc}
         */
        default double asDouble() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asDouble() call");
        }

        /**
         * {@inheritDoc}
         */
        default BigDecimal asDecimal() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asDecimal() call");
        }

        /**
         * {@inheritDoc}
         */
        default String asString() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asString() call");
        }

        /**
         * {@inheritDoc}
         */
        default byte[] asData() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.asData() call");
        }

        /**
         * {@inheritDoc}
         */
        default TransitSpec.Value getItem(int idx) {
            throw new ExtError(ExtError.InternalError, "Invalid Value.getItem() call");
        }

        /**
         * {@inheritDoc}
         */
        default TransitSpec.Value getItem(String name) {
            throw new ExtError(ExtError.InternalError, "Invalid Value.getItem() call");
        }

        /**
         * {@inheritDoc}
         */
        default String getName(int idx) {
            throw new ExtError(ExtError.InternalError, "Invalid Value.getName() call");
        }

        /**
         * {@inheritDoc}
         */
        default int itemCount() {
            throw new ExtError(ExtError.InternalError, "Invalid Value.itemCount() call");
        }
    }

    /**
     * Null value implementation
     */
    static final class NullValue implements BaseValue {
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
    }

    /**
     * Boolean value implementation
     * @param rawValue raw value
     */
    static final record BoolValue(boolean rawValue) implements BaseValue {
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
    }

    /**
     * Int value implementation
     * @param rawValue raw value
     */
    static final record IntValue(int rawValue) implements BaseValue {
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
    }

    /**
     * Long value implementation
     * @param rawValue raw value
     */
    static final record LongValue(long rawValue) implements BaseValue {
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
    }

    /**
     * Float value implementation
     * @param rawValue raw value
     */
    static final record FloatValue(float rawValue) implements BaseValue {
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
    }

    /**
     * Double value implementation
     * @param rawValue raw value
     */
    static final record DoubleValue(double rawValue) implements BaseValue {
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
    }

    /**
     * String value implementation
     * @param rawValue raw value
     */
    static final record StringValue(String rawValue) implements BaseValue {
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
    }

    /**
     * Binary data value implementation
     * @param rawValue raw value
     */
    static final record DataValue(byte[] rawValue) implements BaseValue {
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
    }

    /**
     * Sequence value implementation
     * @param rawValue raw value
     */
    static final record SequenceValue(TransitSpec.Value[] rawValue) implements BaseValue {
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
    }

    /**
     * Map value implementation
     *
     * @param keys map keys
     * @param rawValue raw values
     * @param lookup valid lookup map or null
     */
    static final record MapValue(String[] keys, TransitSpec.Value[] rawValue, Map<String, TransitSpec.Value> lookup)
            implements BaseValue {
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
    }
}
