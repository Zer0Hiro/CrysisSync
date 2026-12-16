/**
 * CrisisSync server application.
 * <p>
 * ServerApp is the entry point and composition root: it reads ServerConfig and creates
 * and wires the server, controllers and DAO at start-up. It is outside the ECB layers,
 * so it may know every layer; at run time nothing calls through it.
 */
package server;
