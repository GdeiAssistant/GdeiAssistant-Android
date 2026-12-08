package cn.gdeiassistant.ui.social

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cn.gdeiassistant.R
import cn.gdeiassistant.model.SocialRelationship
import cn.gdeiassistant.model.SocialUser
import cn.gdeiassistant.ui.components.LingnanStatusTag
import cn.gdeiassistant.ui.components.LingnanTagTone

@Composable
internal fun SocialUserRow(user: SocialUser, onClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SocialUserAvatar(user = user, size = 42.dp)
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = user.nickname,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                user.introduction?.takeIf(String::isNotBlank)?.let { introduction ->
                    Text(
                        text = introduction,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            LingnanStatusTag(
                text = relationshipLabel(user.relationship),
                tone = if (user.relationship == SocialRelationship.MUTUAL) {
                    LingnanTagTone.PRIMARY
                } else {
                    LingnanTagTone.NEUTRAL
                }
            )
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
internal fun relationshipLabel(relationship: SocialRelationship): String = when (relationship) {
    SocialRelationship.SELF -> stringResource(R.string.social_relationship_self)
    SocialRelationship.FOLLOWING -> stringResource(R.string.social_relationship_following)
    SocialRelationship.FOLLOWED_BY -> stringResource(R.string.social_relationship_followed_by)
    SocialRelationship.MUTUAL -> stringResource(R.string.social_relationship_mutual)
    SocialRelationship.NONE -> stringResource(R.string.social_relationship_none)
}

@Composable
internal fun followActionLabel(relationship: SocialRelationship): String = when (relationship) {
    SocialRelationship.FOLLOWING, SocialRelationship.MUTUAL ->
        stringResource(R.string.social_action_unfollow)
    else -> stringResource(R.string.social_action_follow)
}
