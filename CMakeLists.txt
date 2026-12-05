cmake_minimum_required(VERSION 3.20)
project(WrestleManiaShowdown LANGUAGES C CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)
set(BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
FetchContent_Declare(
  raylib
  URL https://github.com/raysan5/raylib/archive/refs/tags/5.5.tar.gz
  DOWNLOAD_EXTRACT_TIMESTAMP TRUE
)
FetchContent_MakeAvailable(raylib)

if(APPLE)
  add_executable(WrestleManiaShowdown MACOSX_BUNDLE src/main.cpp)
else()
  add_executable(WrestleManiaShowdown src/main.cpp)
endif()

target_link_libraries(WrestleManiaShowdown PRIVATE raylib)
