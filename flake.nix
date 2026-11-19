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
              ];

              JAVA_HOME = "${jdk25}/lib/openjdk";

              shellHook = ''
                echo "======================================="
                echo "      Java development environment     "
                echo "======================================="
              '';
            };

        };
    };
}
