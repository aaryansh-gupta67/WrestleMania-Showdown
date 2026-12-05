cmake_minimum_required(VERSION 3.20)
project(WrestleManiaShowdown LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)
set(BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
set(BUILD_SHARED_LIBS OFF CACHE BOOL "" FORCE)
FetchContent_Declare(
  raylib
  GIT_REPOSITORY https://github.com/raysan5/raylib.git
  GIT_TAG 5.5
  GIT_SHALLOW TRUE
)
FetchContent_MakeAvailable(raylib)

if(APPLE)
  add_executable(WrestleManiaShowdown MACOSX_BUNDLE src/main.cpp)
else()
  add_executable(WrestleManiaShowdown src/main.cpp)
endif()

target_link_libraries(WrestleManiaShowdown PRIVATE raylib)
