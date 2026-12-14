# Releases

Thunderbird for Android follows a release train model to ensure timely and predictable releases. This model allows for regular feature rollouts, stability improvements, and bug fixes.

## Branches in the Release Train Model

### Daily

Daily builds are used for initial testing of new features and changes. Feature flags are used to work on features that are not yet ready for consumption.

- **Branch:** `main`
- **Purpose:** Active development of new features and improvements
- **Release Cadence:** Daily
- **Audience:** Developers and highly technical users who want to test the bleeding edge of Thunderbird. Daily builds are unstable and not recommended for production use.
- **Availability:** Daily builds are available on the Play Store internal channel. APKs are available on [ftp.mozilla.org](https://ftp.mozilla.org/pub/thunderbird-mobile/).

### Beta

After features are stabilized in Daily, they are merged into the Beta branch for broader testing. Uplifts are limited to high-impact bug fixes only. The Beta branch serves as a preview of what will be included in the next stable release, allowing for user feedback and final adjustments before general availability.

- **Branch:** `beta`
- **Purpose:** Pre-release testing
- **Release Cadence:** Weekly with the option to skip if not needed
- **Merge Cadence:** Every 4 weeks
- **Audience:** Early adopters and testers. Testers are encouraged to provide error logs and help reproduce issues filed.
- **Availability:** Beta builds are available from the [Play Store](https://play.google.com/store/apps/details?id=net.thunderbird.android.beta) and [F-Droid](https://f-droid.org/packages/net.thunderbird.android.beta).

### Release

This branch represents the stable version of Thunderbird. It is tested and suitable for general use. Uplifts are limited to high-impact bug fixes only.

- **Branch:** `release`
- **Purpose:** Stable releases
- **Release Cadence:** Major releases every 4 weeks. Minor release 2 weeks after a major release with the option to skip if not needed.
- **Merge Cadence:** Every 4 weeks
- **Audience:** General users. Users may be filing bug reports or leaving reviews to express their level of satisfaction.
- **Availability:** Release builds are available from the [Play Store](https://play.google.com/store/apps/details?id=net.thunderbird.android) and [F-Droid](https://f-droid.org/packages/net.thunderbird.android).

## Sample Release Timeline

|          Milestone           |  Details  |  Date  |
|------------------------------|-----------|--------|
| TfA 14.0a1 starts            |           | Aug 28 |
| TfA 12.0                     |           | Sep 1  |
| TfA 13.0b1                   |           | Sep 1  |
| TfA 13.0bX                   | If needed | Sep 8  |
| TfA 12.1                     | If needed | Sep 15 |
| TfA 13.0bX                   | If needed | Sep 15 |
| TfA 13.0bX                   | If needed | Sep 22 |
| TfA merge 13.0 beta->release |           | Sep 22 |
| TfA merge 14.0 main->beta    |           | Sep 25 |
| TfA 15.0a1 starts            |           | Sep 25 |
| TfA 13.0                     |           | Sep 29 |
| TfA 14.0b1                   |           | Sep 29 |

## Feature Flags

Thunderbird for Android uses Feature Flags to disable features not yet ready for consumption.

- On `main`, feature flags are enabled as soon as developers have completed all pull requests related to the feature.
- On `beta`, feature flags remain enabled unless the feature has not been fully completed and the developers would like to pause the feature.
- On `release`, feature flags are disabled until an explicit decision has been made to enable the feature for all users.

## Uplifts

> [!IMPORTANT]
> The development team reviews and approves the code changes. The release team makes the final decision on whether
> to accept the uplift's risk and include it in the target release. Code review approval does not authorize an uplift.
> Only the release team may merge uplift PRs.

Uplifts should be avoided if possible and fixes should ride the train. There are cases, however, where a bug is severe enough to warrant an uplift.
If the urgency of a fix requires it to uplifted to the Beta or Release channel before the next merge, the uplift process must be followed.

### Uplift Criteria

Uplifts to Beta and Release should:

- Be limited to stability, security, or high-impact fixes only. Features must ride the train.
- For Beta uplifts: Have landed in main, tested, and stabilized on the daily channel.
- For Release uplifts: Have landed in beta, tested, and stabilized on the beta channel.
- Have tests, or a strong statement of what can be done in the absence of tests.
- Not change any localizable strings.
- Have a comment in the GitHub issue assessing the reasons the patch is needed and risks involved in taking the patch.

Uplifts can include:
- Major crash fixes.
- High volume startup crash fixes.
- Security fixes.
- Dataloss fixes.
- Fixes for high-impact regressions with broad impact.
- Fixes for high-impact bugs in a major feature.

### Uplift Process

1. The requestor prepares the uplift using the [cherry-picking workflow](#preparing-an-uplift) below and creates a pull request against the target uplift branch.
2. The requestor adds a comment to the pull request with the Approval Request template filled out.
3. The development team reviews and approves the code changes.
4. The release driver, acting on behalf of the release team, assesses the uplift's risk and makes the final decision on whether to accept it, merging if approved, or closing with a comment if rejected.

### Preparing an Uplift

Cherry-pick the source PR's merge commit rather than its individual commits. Keep any additional adjustments in
separate commits on top so reviewers can compare the uplift with the source PR without reconstructing it commit by commit.

The commands assume `upstream` points to `thunderbird/thunderbird-android`, as in the
[Contribution Workflow](../contributing/contribution-workflow.md).

1. Fetch the latest branches and create a branch from the target branch. For example, for an uplift to `beta`:

   ```shell
   git fetch upstream
   git switch -c uplift/beta/fix/12345/short-description upstream/beta
   ```

   This example follows existing uplift branch names. Replace `fix`, `12345`, and `short-description` with the change
   type, original PR number, and description. For an uplift to `release`, use `upstream/release` as the starting point
   and replace `beta` with `release` in the branch name.

2. Choose the source PR:

   - For a Beta uplift, use the original PR's merge commit on `main`.
   - For a Release uplift, normally wait until the Beta uplift has landed, been tested, and stabilized on the Beta
     channel. Then use the Beta uplift PR's merge commit on `beta`, including any Beta-specific adjustments.
   - If the change applies cleanly to both targets without Beta-specific adjustments, a Release uplift can instead be
     prepared from the original PR's merge commit on `main`, in parallel with the Beta uplift. The
     [Uplift Criteria](#uplift-criteria) still require Beta testing and stabilization before Release acceptance.

   Replace `<merge-sha>` with the full SHA of the chosen merge commit. Inspect its parents and check that it is on the
   source branch's first-parent history. This example uses `main`; for a merge commit from `beta`, use `upstream/beta`
   instead of `upstream/main`:

   ```shell
   git show --no-patch --format='%H %P' <merge-sha>
   if git log --first-parent --format=%H upstream/main | grep -Fxq '<merge-sha>'; then
       echo "OK: commit is on the source branch's first-parent history"
   else
       echo "STOP: commit not found on the source branch's first-parent history"
   fi
   ```

   The `git show` output must list exactly two parent SHAs after the commit SHA; otherwise, stop and ask the release
   team. If the history check prints `STOP`, do not proceed. Once both checks pass, cherry-pick the change relative to
   its first parent:

   ```shell
   git cherry-pick -x -m 1 <merge-sha>
   ```

   `-m 1` applies the PR's changes relative to the merge commit's first parent; it does not create another merge commit.
   `-x` records the source commit for traceability.

3. If there are conflicts, resolve only what is needed to apply the original change, stage the resolved files, and run
   `git cherry-pick --continue`. Document conflict resolutions in the PR. If the uplift cannot be applied safely, run
   `git cherry-pick --abort` and ask the release team before proceeding.

4. Commit any further adjustments as separate patches on top. Do not mix unrelated changes into the cherry-picked
   commit. If another PR is required as a dependency, identify it in the uplift request and cherry-pick its merge commit
   separately, in dependency order.

5. Review the complete uplift with `git diff upstream/beta...HEAD` (or `upstream/release...HEAD`). For a single cherry-picked
   PR without conflicts or additional patches, compare its source diff with the uplift using Bash. Use the same
   `<merge-sha>` chosen in step 2, whether it came from `main` or `beta`:

   ```bash
   diff <(git diff '<merge-sha>^1' '<merge-sha>') \
        <(git diff upstream/beta...HEAD)
   ```

   For Release uplifts, use `upstream/release` instead of `upstream/beta`. Inspect any differences: index lines and context
   can differ when the target branch's files differ.

   For multiple PRs, compare each source diff with `git diff <picked-sha>^ <picked-sha>` and review additional patches
   separately. Explain differences caused by the target branch, conflict resolutions, or additional patches.

   Link the Beta uplift PR in the Release uplift PR. If picking from `beta`, review whether its adjustments are also
   appropriate for Release and make any further changes as separate patches. If picking directly from `main`, explain
   how the Release uplift compares with the tested Beta version.

6. Run the relevant tests and checks on the target-branch version. Include the results, original PR links, source commit
   SHAs, additional patches, and any remaining risks in the uplift PR before requesting release-team approval.

## Versioning System

### Version Names

Thunderbird for Android stable release versions follow the `X.Y` format, where:

- **X (Major version):** Incremented for each new release cycle.
- **Y (Patch version):** Incremented when changes are added to an existing major version.

For beta builds, the suffix `b1` is appended, where the number increments for each beta. For daily builds, the suffix `a1` is appended, which remains constant.

### Version Codes

The version code is an internal version number for Android that helps determine whether one version is more recent than another.

The version code for beta and release is an integer value that increments for each new release.

The version code for daily is calculated based on the date and has the format `yDDDHHmm`:

- **y**: The number of years since a base year, with 2023 as the starting point (e.g., 2024 is 1)
- **DDD**: The day of the year in 3 digits, zero-padded
- **HH**: The hour of the day in 2 digits (00–23)
- **mm**: The minute of the hour in 2 digits

For example:

- `2024-02-09 16:45` → `1 | 040 | 16 | 45` → `10401645`
- `2025-10-12 09:23` → `2 | 285 | 09 | 23` → `22850923`
- `2122-02-09 16:45` → `99 | 040 | 16 | 45` → `990401645`

## Milestones

We use GitHub Milestones to track work for each major release. There is only one milestone for the whole major release, so work going into 9.0 and 9.1 would both be in the "Thunderbird 9" milestone. Each milestone has the due date set to the anticipated release date.

There are exactly three open milestones at any given time, some of our automation depends on this being the case. The milestone with the date furthest into the future is the target for the `main` branch, the one closest is the target for the `release` branch. When an uplift occurs, the milestone is changed to the respective next target.

Learn more on the [milestones page](https://github.com/thunderbird/thunderbird-android/milestones)

## Merge Days

Active development occurs on the `main` branch and becomes part of the daily build. Every 4 weeks:

1. `main` is merged into `beta`, for testing.
2. `beta` is merged into `release`, making it publicly available.

On the former, `main` carries over to `beta`, where the community can test the changes as part of “Thunderbird Beta for Testers” (`net.thunderbird.android.beta`) until the next merge day.
On the latter, code that was in beta goes to release, where the general population receives product updates (`net.thunderbird.android`).

When a merge occurs, the version name is carried forward to the next branch, and the alpha/beta suffixes are removed/reset accordingly. For example, let’s say we are shortly before the Thunderbird 9.0 release. The latest releases were Thunderbird 8.1, Thunderbird Beta 9.0b4, and Thunderbird Daily 10.0a1. Here is what happens:

- The `beta` branch is merged to `release`. The resulting version on release changes from 8.1 to 9.0.
  - The version *code* will not be incremented on `release` until the [Shippable Build & Signing](https://github.com/thunderbird/thunderbird-android/actions/workflows/shippable_builds.yml) action is run for the 9.0 release
- The `main` branch is merged to `beta`. The resulting version on beta changes from 9.0b4 to 10.0b1
  - The version *code* will not be incremented on `beta` until the [Shippable Build & Signing](https://github.com/thunderbird/thunderbird-android/actions/workflows/shippable_builds.yml) action is run for the 10.0b1 release
- The `main` branch version number is changed from 10.0a1 to 11.0a1

While the version name changes, it must be ensured that the version code remains on the same sequence for each branch. For example:

- If the version code on the beta branch is 20 at 9.0b4, it will be 21 at 10.0b1.
- If the version code on the release branch is 12 at 8.1, it will be 13 at 9.0.

Our application IDs are specific to the branch they are on. For example:

- Beta always uses `net.thunderbird.android.beta` as the app ID for TfA.
- Release always uses `net.thunderbird.android` as the app ID for TfA.
- Release always uses `com.fsck.k9` as the app ID for K-9.

### Merge Process

The merge process enables various benefits, including:

- Carrying forward main branch history to beta, and beta branch history to release.
- No branch history is lost.
- Git tags are retained in the git log.
- Files/code that is unique per branch can remain that way (e.g. changelog JSON resources, version codes).

**The following steps are taken when merging main into beta:**

1. Lock the main branch with the 'CLOSED TREE (main)' ruleset
2. Send a message to the #tb-mobile-dev:mozilla.org matrix channel to let them know:
   - You will be performing the merge from main into beta
   - The main branch is locked and cannot be changed during the merge
   - You will let them know when the merge is complete and main is re-opened
3. Run `scripts/ci/merges/do_merge.sh beta`
4. Handle merge conflicts if there are any:
   - See conflicting files with `git status`
   - Search for `<<<<` to find conflicts
   - Fix conflicts
   - `git add <file>` each fixed file
   - When all files have been fixed and added, run `git merge --continue`
   - Tip: use the `origin/main` and `origin/beta` branches to diff conflicting files, e.g. `git diff origin/main origin/beta <file>`
5. Review merge results and ensure correctness:
   - Review the changes to `app-thunderbird/build.gradle.kts`, `app-k9mail/build.gradle.kts`, and release note files
   - Confirm `app-thunderbird/src/beta/res/raw/changelog_index.json` only lists beta releases, and
     `app-k9mail/src/release/res/raw/changelog_index.json` and `app-thunderbird/src/release/res/raw/changelog_index.json` only list stable releases.
   - Diff the merge commit with `git diff HEAD~1 HEAD --name-only` and sanity check the files that changed
   - Diff main vs the new beta with `git diff origin/main` or `git difftool -d origin/main` (recommended if you have the tooling set up for it)
6. Push the merge (`git push`)
7. Update milestones (must be done before version increment in main)
   - Open a new milestone for the new version
   - Close the oldest milestone
   - There should always be 3 milestones open (main, beta, release)
8. Submit a pull request that increments the version name in main (e.g. <https://github.com/thunderbird/thunderbird-android/pull/11034>)
9. Once the version increment is merged into main, unlock the branch
10. Send a message to the #tb-mobile-dev:mozilla.org channel to notify of merge completion and that main is re-opened for the new version (e.g. 21.0)

**The following steps are taken when merging beta into release:**

1. Send a message to the #tb-mobile-dev:mozilla.org matrix channel to let them know:
   - You will be performing the merge from beta into release
   - You will let them know when the merge is complete
2. Run `scripts/ci/merges/do_merge.sh release`
3. Handle merge conflicts if there are any:
   - See conflicting files with `git status`
   - Search for `<<<<` to find conflicts
   - Fix conflicts
   - `git add <file>` each fixed file
   - When all files have been fixed and added, run `git merge --continue`
   - Tip: use the `origin/beta` and `origin/release` branches to diff conflicting files, e.g. `git diff origin/beta origin/release <file>`
4. Review merge results and ensure correctness:
   - Review the changes to `app-thunderbird/build.gradle.kts`, `app-k9mail/build.gradle.kts`, and release note files
   - Ensure the release changelog JSON under `app-thunderbird/src/release/res/raw` and `app-k9mail/src/release/res/raw` does not include beta notes
   - Diff the merge commit with `git diff HEAD~1 HEAD --name-only` and sanity check the files that changed
   - Diff beta vs the new release with `git diff origin/beta` or `git difftool -d origin/beta` (recommended if you have the tooling set up for it)
5. Push the merge (`git push`)
6. Send a message to the #tb-mobile-dev:mozilla.org channel to notify of merge completion

Merges are performed with the `do_merge.sh` script.

The following will merge main into beta:
`scripts/ci/merges/do_merge.sh beta`

And the following will merge beta into release:
`scripts/ci/merges/do_merge.sh release`

Be sure to review merge results and ensure correctness before pushing to the repository.

Files of particular importance are:

- app-k9mail/build.gradle.kts
- app-thunderbird/build.gradle.kts
- app-thunderbird/src/{daily,beta,release}/res/raw/changelog_*.json
- app-k9mail/src/release/res/raw/changelog_*.json

The build.gradle.kts files are handled as described under "Merge Days" above. The merge script preserves the destination
branch's changelog JSON, including its index. Review the indexes and release files during the merge checks above.

## Releases

Releases for both K-9 and Thunderbird for Android are automated with github actions.
Daily builds are scheduled with the [Daily Builds](https://github.com/thunderbird/thunderbird-android/actions/workflows/build-daily.yml) action and all builds are performed by the [Shippable Build & Signing](https://github.com/thunderbird/thunderbird-android/actions/workflows/shippable_builds.yml) action.

For the historical manual release process, see [Releasing](HISTORICAL_RELEASE.md).

### Release Process

These are the general steps for a release:

1. Perform merge or uplifts. Each release is the result of either a merge or uplift
2. Draft release notes at [thunderbird-notes](https://github.com/thunderbird/thunderbird-notes)
3. Trigger build via the [Shippable Build & Signing](https://github.com/thunderbird/thunderbird-android/actions/workflows/shippable_builds.yml) action
   - Release notes must be landed to `prod` before triggering [Shippable Build & Signing](https://github.com/thunderbird/thunderbird-android/actions/workflows/shippable_builds.yml), or the build will fail
4. Review the build results by reviewing the action summary and the git commits resulting from the build
   - Confirm `changelog_index.json` lists the new version in version order and that its `changelog_release_*.json` file
     exists under the app's release or beta source set. The release action generates these from `thunderbird-notes`.
   - Make sure the version code is incremented properly and not wildly off
   - Ensure the commits are correct
   - Ensure the symlink `app-metadata` points to the right product at this commit
5. Test the build in the internal testing track
   - Release versions should be thoroughly tested with the test plan in Testrail
   - Beta versions only require a basic smoke test to ensure it installs
6. Document contributors on Thunderbird and K-9 GitHub releases page
   - Contributors can be compiled from the GitHub release notes template that can be generated when editing a release
7. Promote TfA and K-9 releases to production track in Play Store
   - Set rollout to a low rate (generally 10-30%)
   - Betas are only released for TfA. K-9 beta users are advised to use Thunderbird
8. Wait for Play Store review to complete
   - Release versions of TfA and K-9 have managed publishing enabled. Once the review has completed you need to publish the release
   - Beta versions of TfA do not have managed publishing enabled. It will be available once Google has reviewed, even on a weekend
9. Update F-Droid to new TfA and K-9 releases by sending a pull request to [fdroiddata](https://gitlab.com/fdroid/fdroiddata)
10. Send community updates to Matrix channels, and beta or planning mailing lists as needed
11. Approximately 24 hours after initial release to production, assess the following before updating rollout to a higher rate:
    - Crash rates, GitHub issues, install base, and reviews

