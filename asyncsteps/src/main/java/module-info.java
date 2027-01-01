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

/** FutoIn Core AsyncSteps Reference Implementation for Java */
module org.futoin.ri.asyncsteps {
    exports org.futoin.ri.asyncsteps;

    requires transitive org.futoin.api;

    provides org.futoin.api.AsyncSteps with
            org.futoin.ri.asyncsteps.AsyncStepsRI;
    provides org.futoin.api.AsyncTool with
            org.futoin.ri.asyncsteps.AsyncToolRI;
    provides org.futoin.api.Mutex with
            org.futoin.ri.asyncsteps.MutexRI;
/*
// The default c-tors are of little use.
provides org.futoin.api.Throttle with
        org.futoin.ri.asyncsteps.ThrottleRI;
provides org.futoin.api.Limiter with
        org.futoin.ri.asyncsteps.LimiterRI;
*/
}
