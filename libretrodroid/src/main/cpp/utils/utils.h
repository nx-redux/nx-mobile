/*
 *     Copyright (C) 2019  Filippo Scognamiglio
 *
 *     This program is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     This program is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

#ifndef LIBRETRODROID_UTILS_H
#define LIBRETRODROID_UTILS_H

namespace libretrodroid {

class Utils {
public:
    struct ReadResult {
        size_t size;
        char* data;
    };

    static ReadResult readFileAsBytes(const std::string &filePath);
    // Both throw LibretroDroidError (ERROR_LOAD_GAME) when the file can't be read whole. The fd overload takes ownership
    // of the descriptor and closes it on every path, a failure included.
    static ReadResult readFileAsBytes(const int fileDescriptor);

    static size_t getFileSize(FILE* file);

    // [path] with `\` read as a separator and `.` and empty parts dropped. A core joins a disc sheet's line to its folder
    // as written (a Windows `.disk\x.cue`, `./x`), while the frontend names each file by its clean path.
    static std::string cleanPath(const std::string& path);
};

}

#endif //LIBRETRODROID_UTILS_H
