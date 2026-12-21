/*
 * Copyright (C) 2026 The LineageOS Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.samsung.proximityhelper;

/**
 * State machine for the TSP ear-detect override. Kept free of Android imports so
 * the call/route/HAL-reset transitions can be tested on the host with plain javac.
 */
final class EarDetectController {
    interface Io {
        /** Returns the current node value (0..3), or a negative value on read failure. */
        int read();

        /** Writes the decimal value to the dedicated node. */
        boolean write(int value);
    }

    private boolean mOverrideActive;

    boolean isOverrideActive() {
        return mOverrideActive;
    }

    /**
     * Applies one poll/evaluation. Only a HAL value of 1 is raised to 3; 0 is
     * never overwritten, an existing 3 is left untouched, and our own still-active
     * 3 is restored to 1 when the override condition ends.
     *
     * @return the value written (1 or 3), or -1 when no write was made
     */
    int update(boolean shouldBeActive, Io io) {
        int current = io.read();
        if (current < 0) {
            return -1;
        }
        if (current != 3) {
            // HAL reset or rewrote the node (0/1/2): our previous 3 is gone.
            mOverrideActive = false;
        }
        if (shouldBeActive) {
            if (current == 1) {
                if (io.write(3)) {
                    mOverrideActive = true;
                    return 3;
                }
            }
            return -1;
        }
        if (current == 0) {
            return -1;
        }
        if (mOverrideActive && current == 3) {
            if (io.write(1)) {
                mOverrideActive = false;
                return 1;
            }
        }
        return -1;
    }

    /**
     * Releases our override on polling stop / service destroy. Never writes when
     * the node is not currently our 3 (in particular never over HAL's 0).
     *
     * @return the value written (1), or -1 when no write was made
     */
    int release(Io io) {
        if (!mOverrideActive) {
            return -1;
        }
        int current = io.read();
        if (current == 3) {
            if (io.write(1)) {
                mOverrideActive = false;
                return 1;
            }
            return -1;
        }
        if (current >= 0) {
            mOverrideActive = false;
        }
        return -1;
    }
}
