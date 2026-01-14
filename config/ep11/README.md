Licensed Materials - Property of IBM, (C) Copyright IBM Corp  2012, 2024

IBM Z Enterprise PKCS #11 (EP11) Support Program v4.1.2
=======================================================

Provides IBM Enterprise PKCS #11 (EP11) support for the OpenCryptoki EP11
token on Linux to exploit the IBM Crypto Express5S/Express6S/Express7S/Express8S
card (CEX5S/CEX6S/CEX7S/CEX8S) in EP11 Coprocessor Configuration (this
configuration is referred to as CEX5P/CEX6P/CEX7P/CEX8P) on IBM Z.
Together with the library comes a daemon that is needed to route
administrative communication between a Trusted Key Entry Console (TKE)
and the EP11 coprocessor.

The EP11 host library is a low-level user space library that acts as a
transformation layer for the EP11 token and the zcrypt device driver
within the Linux kernel.

Stack Overview
--------------
	Application using PKCS11 cryptography
		|
	OpenCryptoki
		|
	OpenCryptoki EP11 token
		|
	*libep11.so*
		|
	zcrypt device driver within the Linux kernel
		|
	EP11 Coprocessor (CEX5S/CEX6S/CEX7S/CEX8S).

Hardware requirements
---------------------
* IBM z Systems z13
* IBM Crypto Express 5S configured as EP11 Coprocessor (CEX5P)

  or
* IBM z14
* IBM Crypto Express 5S configured as EP11 Coprocessor (CEX5P)
* IBM Crypto Express 6S configured as EP11 Coprocessor (CEX6P)

  or
* IBM z15
* IBM Crypto Express 5S configured as EP11 Coprocessor (CEX5P)
* IBM Crypto Express 6S configured as EP11 Coprocessor (CEX6P)
* IBM Crypto Express 7S configured as EP11 Coprocessor (CEX7P)

  or
* IBM z16
* IBM Crypto Express 6S configured as EP11 Coprocessor (CEX6P)
* IBM Crypto Express 7S configured as EP11 Coprocessor (CEX7P)
* IBM Crypto Express 8S configured as EP11 Coprocessor (CEX8P)

  together with
* IBM Trusted Key Entry Console (TKE) to allow master key setup and
configuration of the CEX5P, CEX6P, CEX7P, or CEX8P.

Supported Linux distributions
--------------------------
SLES15 SP5
RHEL8.8
RHEL9.2
Ubuntu23.10

Software requirements
---------------------
The EP11 TKE daemon needs openSSL in version 3.x or 1.1.x and requires the PAM
libraries to be installed which should be provided by your Linux distribution
(distributed under the BSD license).

This library is needed for the OpenCryptoki EP11 token (version 3.1 or later)
that itself needs a Linux kernel with CEX*P enablement.

Further information on distro support or tested platforms may be found here:
https://www.ibm.com/support/pages/node/6191619


The Trusted Key Entry Console (TKE) needs to be
- 8.0 or later for CEX5P support
- 9.0 or later for CEX6P support
- 9.1 or later for CEX7P support
- 10.0 or later for CEX8P support.


Installation
------------
1. Download the RPM/DEB package from website

   https://www.ibm.com/security/cryptocards/pciecc4/lonzsoftware

   to a temporary directory.
2. In a root shell install the RPM or Debian package with
   * RPM

		 rpm -i <package name>
      or upgrade with

		 rpm -U <package name>
      If you prefer sudo, install with

		 sudo rpm -i <package name>
      or upgrade with

		 sudo rpm -U <package name>
   * Debian

		 dpkg -i <package name>
      If you prefer sudo install with

		 sudo dpkg -i <package name>
3. On some systems it may be needed to update the shared library caches
in a root shell with
		ldconfig
	or if you prefer sudo with
		sudo ldconfig

All sudo commands shall be issued with full path, eg sudo /bin/rpm/

Configuration
-------------
This library does not need any configuration by itself.
The OpenCryptoki EP11 token on the other hand needs to be configured
to work correctly with the hardware. For details please look up the
documentation shipped with the token.


Documentation
-------------
This RPM/DEB package installs documentation to this default location:

		/usr/share/doc/ep11

The scope of this documentation is to describe the EP11 functionality
and the programming API.


Limitations
-----------
The Support Program is available for Linux on IBM Z only. In particular IBM z13
and later. If your distribution is not in the list, use an older 
version of this EP11 Support Program.


Additional tools that are part of the Support Program
-----------------------------------------------------

### EP11 Trusted Key Entry Console (TKE) daemon
Enables communication between the TKE workstation and the EP11
coprocessor.

Please see the EP11TKEd readme for details.

### EP11 Info Tool
Displays various information about EP11 cards and domains.

See the ep11info manpage for more information.

Licensed Materials - Property of IBM, (C) Copyright IBM Corp  2012, 2024
