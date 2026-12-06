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
  set(MACOSX_BUNDLE_BUNDLE_NAME "WrestleMania Showdown")
  set(MACOSX_BUNDLE_GUI_IDENTIFIER "com.btvg95.wms.desktop")
  set(MACOS_ICON "${CMAKE_CURRENT_SOURCE_DIR}/desktop_assets/WrestleManiaShowdown.icns")
  if(EXISTS "${MACOS_ICON}")
    set(MACOSX_BUNDLE_ICON_FILE "WrestleManiaShowdown.icns")
    set_source_files_properties("${MACOS_ICON}" PROPERTIES MACOSX_PACKAGE_LOCATION "Resources")
    add_executable(WrestleManiaShowdown MACOSX_BUNDLE src/main.cpp "${MACOS_ICON}")
  else()
    add_executable(WrestleManiaShowdown MACOSX_BUNDLE src/main.cpp)
  endif()
elseif(WIN32)
  add_executable(WrestleManiaShowdown src/main.cpp desktop_assets/wrestlemania.rc)
else()
  add_executable(WrestleManiaShowdown src/main.cpp)
endif()

target_link_libraries(WrestleManiaShowdown PRIVATE raylib)
