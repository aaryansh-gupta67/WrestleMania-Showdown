cmake_minimum_required(VERSION 3.20)
project(WrestleManiaShowdown LANGUAGES CXX)
set(CMAKE_CXX_STANDARD 17)

add_executable(WrestleManiaShowdown src/main.cpp)
install(TARGETS WrestleManiaShowdown RUNTIME DESTINATION bin BUNDLE DESTINATION .)

include(CPack)
