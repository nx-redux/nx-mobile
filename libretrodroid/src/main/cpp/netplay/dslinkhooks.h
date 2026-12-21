/*
 *     Copyright (C) 2026  nx-mobile contributors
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

#ifndef LIBRETRODROID_DSLINKHOOKS_H
#define LIBRETRODROID_DSLINKHOOKS_H

#include <vector>

#include "nl_netpacket.h"

#include "ndl_link.h"

struct Variable;
struct nx_3ds_link_interface;

// The run loop's side of the DS link (ndl_link.h): melonDS DS's netpacket interface (env 78), the radio state it
// reports, the core's start/stop around a room, and packet delivery.
//
// setNetpacket, forgetCore, configure, radio, preFrame and stopCore run on the frame (GL) thread, the core's emulation
// thread, with coreLock held or no step possible (load, destroy); only that thread creates or destroys the link.
// inRoom, presence, others, hostLeft, downloadPlayStarted, leaveNow and rejoin may run on any thread.
namespace libretrodroid::dslink {
    bool setNetpacket(const nl_netpacket_callback* callbacks);   // SET_NETPACKET_INTERFACE; NULL clears it
    void forgetCore();          // the core is gone or about to be replaced: drop its callbacks and the link
    void configure(const std::vector<Variable>& vars);   // the nx_nds_link* variables: create, replace or end the link
    // A core that runs its own room (Azahar, nx_3ds_link.h): presence, inRoom, leaveNow and rejoin go to it.
    // nullptr: that room is gone. The calls are made under this module's lock, never after the nullptr returns.
    void setCoreRoom(struct ::nx_3ds_link_interface* room);
    void setCable(int state);   // ndl_cable: the phone-to-phone cable beside the Wi-Fi; any thread
    void setNetwork(int64_t handle);   // the Wi-Fi network handle the link's sockets bind to; 0 = the default network
    // The phone's own networks (its hotspot), which no Network handle covers; any thread.
    void setLocalNetworks(const std::vector<ndl_subnet>& nets);
    // A core's own socket onto the cable's network (cable != 0) or the Wi-Fi: the route_socket a core-room core is given.
    void routeCoreSocket(int fd, int cable);
    void radio(unsigned state); // NX_ENVIRONMENT_SET_NDS_RADIO, from inside retro_run
    void preFrame();            // start/stop the core around a room, deliver queued packets; never holds the frame
    void frameBegin();          // around retro_run while a room is open: timing stats for the diagnostics line
    void frameEnd();
    void stopCore();            // the core's stop() if its session is open, then the link ends; before retro_unload_game
    bool inRoom();
    int presence();             // ndl_presence: 0 out, 1 seeking a room, 2 in a room
    int others();               // other devices in the room, 0 in none; -1: the core's room does not say
    int hostLeft();             // the core's count of hosts lost to them leaving the room; 0 without one
    bool downloadPlayStarted(); // a game received over DS Download Play booted (the DS core says so)
    void leaveNow();            // leave without the radio-off linger, and stay out until rejoin
    void rejoin();              // undoes leaveNow: a session's room again, or the automatic route's search
}

#endif //LIBRETRODROID_DSLINKHOOKS_H
