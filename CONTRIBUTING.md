# Contributing to Rain-island

Thanks for your interest in this project. Contributions are welcome.

## How to contribute

1. Fork the repository and create a branch for your change.
2. Make the change and describe it clearly in the commit message.
3. Open a pull request against `main`.

## Do not commit secrets

Never commit a signing keystore, passwords, or API keys. Add new secret filenames to `.gitignore` in the same change that introduces them.

The Play upload keystore is not replaceable. Losing it means losing the ability to update the app on Play. Keep it outside the repository.

## Do not add Samsung's assets

Icons, wallpapers, and fonts from Samsung stay out of this repo. Those are theirs. Draw original artwork, or use the wallpaper and app icons already on the device.

## License

By contributing, you agree that your contributions are licensed under the [MIT License](LICENSE).
