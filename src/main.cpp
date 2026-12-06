#include "raylib.h"
#include "../desktop_assets/embedded_assets.h"
#include <algorithm>
#include <cmath>
#include <cstdio>
#include <string>

enum class Action { Idle, Move, Punch, Kick, Grapple, Finisher, KnockedDown, Pinning, Pinned };

struct Fighter {
    float x, y, z = 0, vz = 0;
    bool facingRight = true, isPlayer = true;
    float hp = 120.0f, maxHp = 120.0f, momentum = 0.0f;
    Action action = Action::Idle;
    float timer = 0.0f, duration = 0.0f, knockTimer = 0.0f;
    bool hitApplied = false;
    Color gearColor;
};

int main() {
    const int W = 1100, H = 680;
    InitWindow(W, H, "WrestleMania Showdown - Mission Control");
    SetTargetFPS(60);

    Image logoImg = LoadImageFromMemory(".png", WM_LOGO_PNG, (int)WM_LOGO_PNG_LEN);
    Texture2D logoTex = {0};
    if (logoImg.data != nullptr) {
        SetWindowIcon(logoImg);
        logoTex = LoadTextureFromImage(logoImg);
        UnloadImage(logoImg);
    }

    Image arenaImg = LoadImageFromMemory(".jpg", WM_ARENA_JPG, (int)WM_ARENA_JPG_LEN);
    Texture2D arenaTex = {0};
    if (arenaImg.data != nullptr) {
        arenaTex = LoadTextureFromImage(arenaImg);
        UnloadImage(arenaImg);
    }

    bool inMenu = true, matchOver = false, playerWon = false;
    Fighter p{340, 410, 0, 0, true, true, 120, 120, 0, Action::Idle, 0, 0, 0, false, {0, 229, 255, 255}};
    Fighter cpu{760, 410, 0, 0, false, false, 120, 120, 0, Action::Idle, 0, 0, 0, false, {255, 46, 84, 255}};

    bool pinActive = false, pinnerIsPlayer = true;
    float pinElapsed = 0.0f, escapeProgress = 0.0f, aiThink = 0.2f;
    std::string bannerText = "SHOWDOWN BEGINS!";
    float bannerTimer = 1.6f, bannerScale = 2.0f;

    auto resetMatch = [&]() {
        p = {340, 410, 0, 0, true, true, 120, 120, 0, Action::Idle, 0, 0, 0, false, {0, 229, 255, 255}};
        cpu = {760, 410, 0, 0, false, false, 120, 120, 0, Action::Idle, 0, 0, 0, false, {255, 46, 84, 255}};
        pinActive = false; pinElapsed = 0; escapeProgress = 0;
        matchOver = false; bannerText = "FIGHT!"; bannerTimer = 1.4f; bannerScale = 2.0f;
    };

    auto triggerBanner = [&](const std::string& msg, float dur = 1.3f) {
        bannerText = msg; bannerTimer = dur; bannerScale = 2.0f;
    };

    while (!WindowShouldClose()) {
        float dt = std::min(GetFrameTime(), 0.05f);

        if (inMenu) {
            if (IsKeyPressed(KEY_ENTER) || IsKeyPressed(KEY_SPACE)) {
                resetMatch();
                inMenu = false;
            }
        } else if (matchOver) {
            if (IsKeyPressed(KEY_R) || IsKeyPressed(KEY_ENTER)) resetMatch();
            if (IsKeyPressed(KEY_ESCAPE)) inMenu = true;
        } else {
            if (bannerTimer > 0) {
                bannerTimer -= dt;
                bannerScale += (1.0f - bannerScale) * std::min(1.0f, dt * 14.0f);
            }

            if (pinActive) {
                pinElapsed += dt;
                if (!pinnerIsPlayer && (IsKeyPressed(KEY_J) || IsKeyPressed(KEY_K) || IsKeyPressed(KEY_L) || IsKeyPressed(KEY_SPACE))) {
                    escapeProgress += 0.22f * (0.4f + (p.hp / p.maxHp));
                }
                if (pinnerIsPlayer) {
                    float rate = (cpu.hp / cpu.maxHp <= 0.12f) ? 0.05f : ((cpu.hp / cpu.maxHp <= 0.30f) ? 0.45f : 1.1f);
                    escapeProgress += rate * dt;
                }
                if (escapeProgress >= 1.0f && pinElapsed < 2.85f) {
                    pinActive = false;
                    Fighter& esc = pinnerIsPlayer ? cpu : p;
                    Fighter& pinr = pinnerIsPlayer ? p : cpu;
                    esc.action = Action::Idle; pinr.action = Action::Idle;
                    pinr.x += (pinr.x >= esc.x ? 90.0f : -90.0f);
                    triggerBanner("KICK OUT!");
                } else if (pinElapsed >= 2.85f) {
                    pinActive = false; matchOver = true; playerWon = pinnerIsPlayer;
                    triggerBanner(playerWon ? "3! NEW CHAMPION!" : "3! DEFEAT!", 3.0f);
                }
            } else {
                // Player movement
                if (p.action == Action::Idle || p.action == Action::Move) {
                    float mx = (IsKeyDown(KEY_D) ? 1.0f : 0.0f) - (IsKeyDown(KEY_A) ? 1.0f : 0.0f);
                    float my = (IsKeyDown(KEY_S) ? 1.0f : 0.0f) - (IsKeyDown(KEY_W) ? 1.0f : 0.0f);
                    p.x = std::clamp(p.x + mx * 300.0f * dt, 140.0f, 960.0f);
                    p.y = std::clamp(p.y + my * 230.0f * dt, 240.0f, 560.0f);
                    p.action = (mx != 0 || my != 0) ? Action::Move : Action::Idle;
                    if (mx != 0) p.facingRight = mx > 0;
                    else p.facingRight = (cpu.x >= p.x);

                    if (IsKeyPressed(KEY_J)) { p.action = Action::Punch; p.timer = 0; p.duration = 0.25f; p.hitApplied = false; }
                    else if (IsKeyPressed(KEY_K)) { p.action = Action::Kick; p.timer = 0; p.duration = 0.34f; p.hitApplied = false; }
                    else if (IsKeyPressed(KEY_L)) {
                        float dist = std::hypot(cpu.x - p.x, cpu.y - p.y);
                        if (cpu.action == Action::KnockedDown && dist < 110.0f) {
                            pinActive = true; pinnerIsPlayer = true; pinElapsed = 0; escapeProgress = 0;
                            p.action = Action::Pinning; cpu.action = Action::Pinned;
                            triggerBanner("PIN ATTEMPT!");
                        } else {
                            p.action = Action::Grapple; p.timer = 0; p.duration = 0.45f; p.hitApplied = false;
                        }
                    } else if (IsKeyPressed(KEY_SPACE) && p.momentum >= 100.0f) {
                        p.action = Action::Finisher; p.timer = 0; p.duration = 0.6f; p.hitApplied = false;
                        p.momentum = 0; p.vz = 260.0f; triggerBanner("FINISHER!");
                    }
                }

                // CPU AI
                if (cpu.action == Action::Idle || cpu.action == Action::Move) {
                    float dx = p.x - cpu.x, dy = p.y - cpu.y;
                    float dist = std::max(1.0f, std::hypot(dx, dy));
                    cpu.facingRight = (dx >= 0);
                    if (p.action == Action::KnockedDown && p.hp / p.maxHp <= 0.35f) {
                        if (dist < 95.0f) {
                            pinActive = true; pinnerIsPlayer = false; pinElapsed = 0; escapeProgress = 0;
                            cpu.action = Action::Pinning; p.action = Action::Pinned;
                            triggerBanner("TAP TO KICK OUT!");
                        } else {
                            cpu.x += (dx / dist) * 260.0f * dt;
                            cpu.y += (dy / dist) * 200.0f * dt;
                            cpu.action = Action::Move;
                        }
                    } else if (dist > 95.0f) {
                        cpu.x += (dx / dist) * 220.0f * dt;
                        cpu.y += (dy / dist) * 180.0f * dt;
                        cpu.action = Action::Move;
                    } else {
                        aiThink -= dt;
                        if (aiThink <= 0) {
                            aiThink = 0.38f;
                            if (cpu.momentum >= 100.0f) { cpu.action = Action::Finisher; cpu.timer = 0; cpu.duration = 0.6f; cpu.hitApplied = false; cpu.momentum = 0; }
                            else if (GetRandomValue(0, 2) == 0) { cpu.action = Action::Grapple; cpu.timer = 0; cpu.duration = 0.45f; cpu.hitApplied = false; }
                            else if (GetRandomValue(0, 1) == 0) { cpu.action = Action::Kick; cpu.timer = 0; cpu.duration = 0.34f; cpu.hitApplied = false; }
                            else { cpu.action = Action::Punch; cpu.timer = 0; cpu.duration = 0.25f; cpu.hitApplied = false; }
                        }
                    }
                }

                // Step attacks & physics
                auto stepFighter = [&](Fighter& a, Fighter& d) {
                    if (a.z > 0 || a.vz > 0) { a.z += a.vz * dt; a.vz -= 900.0f * dt; if (a.z <= 0) { a.z = 0; a.vz = 0; } }
                    if (a.action == Action::KnockedDown) {
                        a.knockTimer -= dt;
                        if (a.knockTimer <= 0) { a.action = Action::Idle; if (a.hp <= 0) a.hp = 10.0f; }
                        return;
                    }
                    if (a.action == Action::Punch || a.action == Action::Kick || a.action == Action::Grapple || a.action == Action::Finisher) {
                        a.timer += dt;
                        if (!a.hitApplied && a.timer >= a.duration * 0.4f && d.action != Action::KnockedDown) {
                            float range = (a.action == Action::Finisher) ? 145.0f : 112.0f;
                            if (std::abs(d.x - a.x) <= range && std::abs(d.y - a.y) <= 55.0f) {
                                a.hitApplied = true;
                                float dmg = (a.action == Action::Finisher) ? 34.0f : (a.action == Action::Grapple ? 19.0f : (a.action == Action::Kick ? 13.0f : 8.0f));
                                d.hp = std::max(0.0f, d.hp - dmg);
                                if (a.action != Action::Finisher) a.momentum = std::min(100.0f, a.momentum + dmg * 1.1f);
                                if (a.action == Action::Grapple || a.action == Action::Finisher || d.hp / d.maxHp <= 0.45f) {
                                    d.action = Action::KnockedDown;
                                    d.knockTimer = (d.hp <= 0) ? 5.5f : 3.2f;
                                    if (a.isPlayer && d.hp / d.maxHp <= 0.35f) triggerBanner("KNOCKDOWN! PIN NOW [L]");
                                }
                            }
                        }
                        if (a.timer >= a.duration) a.action = Action::Idle;
                    }
                };
                stepFighter(p, cpu);
                stepFighter(cpu, p);
            }
        }

        BeginDrawing();
        ClearBackground({5, 12, 20, 255});

        if (arenaTex.id != 0) {
            DrawTexturePro(
                arenaTex,
                {0.0f, 0.0f, (float)arenaTex.width, (float)arenaTex.height},
                {0.0f, 0.0f, (float)W, (float)H},
                {0.0f, 0.0f},
                0.0f,
                inMenu ? Fade(WHITE, 0.42f) : Fade(WHITE, 0.22f)
            );
            DrawRectangle(0, 0, W, H, {5, 12, 20, inMenu ? (unsigned char)145 : (unsigned char)185});
        }

        if (inMenu) {
            if (logoTex.id != 0) {
                DrawTexturePro(
                    logoTex,
                    {0.0f, 0.0f, (float)logoTex.width, (float)logoTex.height},
                    {(W - 240.0f) * 0.5f, 64.0f, 240.0f, 240.0f},
                    {0.0f, 0.0f},
                    0.0f,
                    WHITE
                );
            }
            const char* title = "WRESTLEMANIA SHOWDOWN";
            int tw = MeasureText(title, 44);
            DrawText(title, (W - tw) / 2, 326, 44, {255, 184, 0, 255});

            const char* sub = "MISSION CONTROL 2D WRESTLING ENGINE";
            int sw = MeasureText(sub, 20);
            DrawText(sub, (W - sw) / 2, 382, 20, {0, 229, 255, 255});

            DrawRectangle(110, 442, W - 220, 62, {12, 22, 36, 220});
            DrawRectangleLinesEx({110, 442, (float)(W - 220), 62}, 1.5f, {0, 229, 255, 140});
            const char* controls = "MOVE: WASD   |   PUNCH: J   |   KICK: K   |   GRAPPLE / PIN: L   |   FINISHER: SPACE";
            int cw = MeasureText(controls, 18);
            DrawText(controls, (W - cw) / 2, 464, 18, LIGHTGRAY);

            const char* cta = "PRESS [ENTER] TO ENTER THE RING";
            int ctaw = MeasureText(cta, 24);
            DrawText(cta, (W - ctaw) / 2, 548, 24, {0, 230, 118, 255});
        } else {
            // Ring mat, corner posts & ropes
            DrawRectangle(110, 210, 880, 380, {22, 30, 46, 245});
            DrawRectangleLinesEx({110, 210, 880, 380}, 4, {0, 229, 255, 200});
            DrawCircleLines(550, 400, 75, {255, 184, 0, 130});
            DrawRectangle(102, 202, 16, 16, {0, 229, 255, 255});
            DrawRectangle(982, 202, 16, 16, {255, 46, 84, 255});
            DrawRectangle(102, 582, 16, 16, {0, 229, 255, 255});
            DrawRectangle(982, 582, 16, 16, {255, 46, 84, 255});

            auto drawFighter = [&](const Fighter& f) {
                DrawEllipse((int)f.x, (int)f.y + 4, 26, 9, {0, 0, 0, 145});
                float fy = f.y - f.z;
                if (f.action == Action::KnockedDown || f.action == Action::Pinned) {
                    DrawRectangleRounded({f.x - 35, fy - 12, 70, 20}, 0.4f, 6, f.gearColor);
                    DrawCircle((int)(f.x - 42), (int)(fy - 4), 11, {220, 170, 135, 255});
                } else {
                    DrawRectangleRounded({f.x - 16, fy - 56, 32, 42}, 0.3f, 6, f.gearColor);
                    DrawCircle((int)f.x, (int)(fy - 68), 12, {220, 170, 135, 255});
                    int dir = f.facingRight ? 1 : -1;
                    if (f.action == Action::Punch) DrawLineEx({f.x, fy - 45}, {f.x + dir * 48, fy - 45}, 8, WHITE);
                    if (f.action == Action::Kick) DrawLineEx({f.x, fy - 24}, {f.x + dir * 52, fy - 38}, 9, GOLD);
                }
            };
            if (p.y <= cpu.y) { drawFighter(p); drawFighter(cpu); } else { drawFighter(cpu); drawFighter(p); }

            // HUD
            DrawRectangle(40, 24, 420, 68, {15, 20, 30, 235});
            DrawText("PLAYER 1", 54, 32, 16, {0, 229, 255, 255});
            DrawRectangle(54, 54, (int)(380 * (p.hp / p.maxHp)), 14, {0, 229, 255, 255});
            DrawRectangle(54, 74, (int)(380 * (p.momentum / 100.0f)), 7, GOLD);

            DrawRectangle(640, 24, 420, 68, {15, 20, 30, 235});
            DrawText("CPU RIVAL", 955, 32, 16, {255, 46, 84, 255});
            DrawRectangle(654, 54, (int)(380 * (cpu.hp / cpu.maxHp)), 14, {255, 46, 84, 255});
            DrawRectangle(654, 74, (int)(380 * (cpu.momentum / 100.0f)), 7, GOLD);

            if (pinActive) {
                int count = (pinElapsed >= 1.8f) ? 2 : ((pinElapsed >= 0.85f) ? 1 : 0);
                char buf[64];
                std::snprintf(buf, sizeof(buf), "PIN COUNT: %d / 3", count);
                DrawText(buf, 430, 145, 34, GOLD);
            }
            if (bannerTimer > 0) {
                int fontSize = (int)(26 * bannerScale);
                int tw = MeasureText(bannerText.c_str(), fontSize);
                DrawText(bannerText.c_str(), (W - tw) / 2, 110, fontSize, GOLD);
            }
            if (matchOver) {
                DrawRectangle(310, 260, 480, 150, {10, 14, 22, 235});
                DrawRectangleLinesEx({310, 260, 480, 150}, 2, GOLD);
                DrawText(playerWon ? "VICTORY BY PINFALL!" : "DEFEAT BY PINFALL!", 370, 290, 30, playerWon ? GREEN : RED);
                DrawText("PRESS [R] REMATCH  |  [ESC] MENU", 375, 355, 18, WHITE);
            }
        }
        EndDrawing();
    }

    if (logoTex.id != 0) UnloadTexture(logoTex);
    if (arenaTex.id != 0) UnloadTexture(arenaTex);
    CloseWindow();
    return 0;
}
