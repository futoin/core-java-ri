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
import java.math.BigInteger;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.futoin.api.spec.TransitSpec;
import org.futoin.api.spec.TypeSpec;

/**
 * A namespace for TransitSpec.StorageClass implementations
 * @hidden
 */
final class StorageClassRI {
    /** ignore */
    private StorageClassRI() {}

    /** persistence storage class map */
    private static final Map<String, NumberStorageClass> s_storageClassMap;

    /** decimal storage class regular expression */
    private static final Pattern reDecimalStorageClass;

    static {
        var storageClassMap = new HashMap<String, NumberStorageClass>();

        for (var item : TransitSpec.StorageClass.DefaultClasses.values()) {
            storageClassMap.put(item.name, new NumberStorageClass(item));
        }

        s_storageClassMap = Collections.unmodifiableMap(storageClassMap);
        reDecimalStorageClass = Pattern.compile(TransitSpec.RE_DECIMAL_STORAGE_CLASS);
    }

    /**
     * Get storage class
     * @param name of the storage class, including special decimal configuration
     * @return storage class or null
     */
    static TransitSpec.StorageClass getStorageClass(String name) {
        var storageClass = s_storageClassMap.get(name);

        if (storageClass != null) {
            return storageClass;
        }

        var m = reDecimalStorageClass.matcher(name);

        if (m.matches()) {
            var precision = Integer.parseInt(m.group("p"));
            var scale = Integer.parseInt(m.group("s"));
            var intMax = new BigInteger("9".repeat(precision));
            var max = new BigDecimal(intMax, scale);
            var min = max.negate();

            return new NumberStorageClass(
                    name,
                    Set.of(TypeSpec.TYPE_decimal),
                    TransitSpec.Value.StorageType.T_decimal,
                    min,
                    max,
                    Optional.of(precision),
                    Optional.of(scale),
                    min.toString().length());
        }

        return null;
    }

    /**
     * Common storage class description for Numbers
     * @param value original constraint text
     * @param types FTN3 type
     * @param storageType storage type
     * @param min min value for storage
     * @param max max value for storage
     * @param precision type-specific precision for the value
     * @param scale type-specific
     * @param maxStrLen maximum required for string representation
     */
    public static record NumberStorageClass(
            String value,
            Set<String> types,
            TransitSpec.Value.StorageType storageType,
            Number min,
            Number max,
            Optional<Integer> precision,
            Optional<Integer> scale,
            Integer maxStrLen)
            implements TransitSpec.StorageClass {
        /**
         * C-tor
         * @param type type
         */
        public NumberStorageClass(DefaultClasses type) {
            this(
                    type.name,
                    type.types,
                    type.storageType,
                    type.min,
                    type.max,
                    Optional.empty(),
                    Optional.empty(),
                    type.min.toString().length());
        }
    }
}
