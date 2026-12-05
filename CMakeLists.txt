cmake_minimum_required(VERSION 3.20)
project(WrestleManiaShowdown LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 17)
set(CMAKE_CXX_STANDARD_REQUIRED ON)

include(FetchContent)
set(BUILD_EXAMPLES OFF CACHE BOOL "" FORCE)
FetchContent_Declare(
  raylib
  GIT_REPOSITORY https://github.com/raysan5/raylib.git
  GIT_TAG 5.5
)
FetchContent_MakeAvailable(raylib)

if(APPLE)
  add_executable(WrestleManiaShowdown MACOSX_BUNDLE src/main.cpp)
  set(CPACK_GENERATOR "DragNDrop")
elseif(WIN32)
  add_executable(WrestleManiaShowdown src/main.cpp)
  set(CPACK_GENERATOR "ZIP")
else()
  add_executable(WrestleManiaShowdown src/main.cpp)
  set(CPACK_GENERATOR "TGZ")
endif()

target_link_libraries(WrestleManiaShowdown PRIVATE raylib)
install(TARGETS WrestleManiaShowdown RUNTIME DESTINATION bin BUNDLE DESTINATION .)
include(CPack)
