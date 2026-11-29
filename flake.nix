{
  description = "Java development environment";

  inputs = {
    nixpkgs.url = "github:NixOS/nixpkgs/nixos-unstable";
    flake-parts.url = "github:hercules-ci/flake-parts";
  };

  outputs =
    inputs@{ flake-parts, ... }:
    flake-parts.lib.mkFlake { inherit inputs; } {
      systems = [
        "x86_64-linux"
        "aarch64-linux"
        "x86_64-darwin"
        "aarch64-darwin"
      ];

      perSystem =
        { pkgs, lib, ... }:
        {

          devShells.default =
            with pkgs;
            mkShell {
              name = "java-dev-shell";

              buildInputs = [
                nil
                nixd

                # java
                jdk25

                # rust
                rustc
                rust-analyzer
                cargo
                gcc
                rustfmt
                clippy
              ];

              JAVA_HOME = "${jdk25}/lib/openjdk";
              RUST_SRC_PATH = "${pkgs.rust.packages.stable.rustPlatform.rustLibSrc}";

              shellHook = ''
                echo "======================================="
                echo "      Java development environment     "
                echo "======================================="
              '';
            };

        };
    };
}
